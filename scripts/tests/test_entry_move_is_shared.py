"""A manual move is decided in one place, so a bug in it is visible on every client at once.

The reported failure was a desktop-only "could not move the entry": the shared engine, the shared
list and the shared commit path were all correct, and the difference lived in the desktop's own
adapter. Rules that each host re-implements can only be tested by that host, so they drift, and a
drift is invisible on the clients nobody is looking at. This guard states the arrangement:

  * `EntryMovePolicy` in `:shared-domain` owns the gate, the identity lookup, the neighbour check
    and the source positions;
  * the desktop adapter (`DesktopEntryMove`) and the Android controller (`AndroidVaultController`)
    ask it, and carry no second copy of the gate;
  * the iPhone reaches the same policy through `SharedEntryListAdapter`, whose permutation form is
    pinned against the swap form by `EntryMovePolicyTest` on the shared JVM lane.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
DOMAIN = ROOT / "shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain"
DESKTOP_CONTROL = ROOT / "desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control"
ANDROID_VIEW = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp/View"
IOS = ROOT / "ios/App/Sources"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def strip_comments(source: str) -> str:
    """Source with /* … */ and // … removed, so prose cannot satisfy a code assertion."""
    without_blocks = re.sub(r"/\*.*?\*/", "", source, flags=re.S)
    return re.sub(r"//[^\n]*", "", without_blocks)


class ManualMoveIsSharedTest(unittest.TestCase):
    def test_the_rule_lives_in_the_shared_domain(self):
        policy = read(DOMAIN / "EntryManualMove.kt")
        self.assertIn("object EntryMovePolicy", policy)
        self.assertIn("fun plan(", policy)
        self.assertIn("fun showsStoredOrder(", policy)
        # The refusals are the shared vocabulary; a host may not invent its own reasons.
        for reason in ("FILTERED", "EDGE", "MISSING", "STALE_VIEW", "POSITION_CHANGED"):
            self.assertIn(reason, policy)
        # Nothing host-flavoured may leak into the shared rule. Prose may name the old host
        # behaviour (the KDoc explains why the rule exists), code may not depend on it.
        code = strip_comments(policy)
        for forbidden in ("import android", "import java", "import androidx", "VaultCardState",
                          "EntryListPresentation", "SecretKey", "Context", "suspend "):
            self.assertNotIn(forbidden, code)

    def test_the_desktop_adapter_asks_the_rule_and_keeps_only_its_own_row_instances(self):
        desktop = read(DESKTOP_CONTROL / "DesktopEntryMove.kt")
        self.assertIn("EntryMovePolicy.plan(", desktop)
        self.assertIn("EntryMovePolicy.canMove(", desktop)
        # No second gate, and no second copy of the neighbour/position arithmetic.
        for hand_rolled in ("canDrag()", "sourceIndex(", "getOrNull(from + delta)", "swapEntries"):
            self.assertNotIn(hand_rolled, desktop)
        # What it does own: the frame's exact row instances and the write through this host.
        self.assertIn("IdentityHashMap", desktop)
        self.assertIn("saveMove(", desktop)

    def test_the_android_controller_asks_the_same_rule(self):
        android = read(ANDROID_VIEW / "AndroidVaultController.kt")
        move = android[android.index("fun onItemMove("):]
        move = move[:move.index("\n    private fun currentSelection(")]
        self.assertIn("EntryMovePolicy.plan(", move)
        self.assertIn("EntryMoveDecision.Swap", move)
        self.assertIn("entries.swapEntries(decision.fromSource, decision.toSource)", move)
        # The gate is the shared gate, not a local canDrag() opinion.
        self.assertNotIn("presentation.canDrag()", move)
        # Android still owns its persistence: the swap, the republish and the save.
        self.assertIn("presentation.showReorderedEntries()", move)
        self.assertIn("saveEntries(false)", move)

    def test_the_iphone_runs_the_same_kotlin_rule_and_no_swift_copy_of_it(self):
        adapter = read(IOS / "SharedEntryListAdapter.swift")
        store = read(IOS / "VaultStore.swift")
        # Kotlin decides; the Swift side marshals ids and kinds and applies the answer.
        self.assertIn("EntryMovePolicy.shared.answer(", adapter)
        self.assertIn("EntryMovePolicy.shared.canMove(", adapter)
        self.assertIn("SharedEntryListAdapter.moveAnswer(", store)
        self.assertIn("SharedEntryListAdapter.canMove(", store)
        self.assertIn("proposed.swapAt(Int(answer.fromSource), Int(answer.toSource))", store)
        # The Swift projection that used to reorder the vault is gone: a destination permutation
        # computed in Swift is a second implementation of the rule in the one client that cannot be
        # tested on the shared lane.
        self.assertNotIn("reorderedIndices", adapter)
        self.assertNotIn("reorderedIndices", store)
        for path in sorted((IOS).glob("*.swift")):
            self.assertNotIn("reorderedIndices", read(path),
                             "%s reorders the vault in Swift" % path.name)
        # The two shapes hosts use it in are one rule: the shared lane executes both and compares
        # them (`EntryMovePolicyTest.thePermutationAndTheSwapAreTheSameRule`).
        shared_test = read(ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp/Utilities"
                                  "/EntryMovePolicyTest.kt")
        self.assertIn("fun thePermutationAndTheSwapAreTheSameRule(", shared_test)
        self.assertIn("reorderedIndices(rows, selection(category), index, target)", shared_test)

    def test_the_shipped_ios_library_carries_no_reorder_gate(self):
        """`OfflineOTPKit` is linked into the app: a gate in it is a second answer waiting for a caller.

        The gate used to live there as `EntryListQuery.canReorder`. It is now `EntryMovePolicy`'s,
        and the Swift comparison the tests need is an oracle in the test target, where nothing
        shipped can reach it.
        """
        for path in sorted((ROOT / "ios/Sources").rglob("*.swift")):
            self.assertNotIn("canReorder", read(path), "%s carries its own reorder gate" % path.name)
        oracle = read(ROOT / "ios/Tests/OfflineOTPKitTests/EntryListProjectionOracle.swift")
        self.assertIn("var canReorderOracle: Bool", oracle)
        for path in sorted((ROOT / "ios/App/Sources").rglob("*.swift")):
            self.assertNotIn("canReorderOracle", read(path), "%s reads the test oracle" % path.name)

    def test_the_shared_rule_has_exactly_one_gate_definition(self):
        """`canReorder` must not be restated: one predicate, read by the policy and by every host."""
        policy = read(DOMAIN / "EntryListPolicy.kt")
        self.assertEqual(1, policy.count("fun canReorderSelection("))
        self.assertEqual(1, policy.count("fun canReorder(selection: EntryListSelection): Boolean = canReorderSelection(selection)"))
        self.assertEqual(1, policy.count("fun categoryOfKind("))
        self.assertIn("fun category(kind: String): String = categoryOfKind(kind)", policy)
        # A host may read the gate; it may not write it again.
        for path in list(DESKTOP_CONTROL.glob("*.kt")) + [ANDROID_VIEW / "AndroidVaultController.kt"]:
            source = read(path)
            self.assertNotRegex(source, r"searchQuery\.isBlank\(\)",
                                "%s restates the reorder gate" % path.name)
            self.assertNotRegex(source, r"selection\.text\.isBlank\(\)",
                                "%s restates the reorder gate" % path.name)

    def test_the_frame_offers_a_move_from_the_same_predicate_that_accepts_one(self):
        frame = read(ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault"
                            "/VaultProjection.kt")
        self.assertIn("EntryMovePolicy.canMove(", frame)
        # The arrows the desktop, Android and the iPhone all draw come from this frame, and the
        # press is decided by `EntryMovePolicy.plan`: both read `canMove`, so an offered arrow is
        # always a move some client will accept.
        self.assertNotIn("presentation.canDrag()", frame)

    def test_every_client_show_the_move_affordance_from_the_same_gate(self):
        """Both phones and the desktop enable the arrows/drag from the frame, not from a local flag."""
        for path in (ROOT / "ui-foundation/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultView.kt",
                     ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt"):
            source = read(path)
            self.assertIsNotNone(re.search(r"canMove|movable\(", source), path.name)


if __name__ == "__main__":
    unittest.main()
