"""Source guards for reported Swift compiler regressions, not Xcode build evidence."""
import re
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCES = ROOT / 'ios/App/Sources'


class SwiftBridgeCompileContractsTest(unittest.TestCase):
    def test_oath_copy_unwraps_optional_kinds_without_force_unwrap(self):
        host = (SOURCES / 'ComposeVaultHost.swift').read_text()
        writer = (SOURCES / 'HardwareOathWriter.swift').read_text()
        self.assertIn('guard let kind = entry.kind,', host)
        # The seed-copy authority unwraps the stored entry's optional kind with `guard let ... else`,
        # not a force unwrap, beside the same OathCopyPolicy().names call the other site makes.
        self.assertIn('let kind = self.store.entries[index].kind else { return false }', host)
        self.assertIn('let kind = entry.kind,', writer)
        for source in [host, writer]:
            self.assertNotIn('entry.kind.rawValue', source)
            self.assertNotIn('store.entries[index].kind.rawValue', source)
            self.assertNotIn('.kind!.rawValue', source)
        self.assertEqual(2, host.count('OathCopyPolicy().names(kind: kind.rawValue,'))
        self.assertIn('OathCopyPolicy().names(kind: kind.rawValue,', writer)

    def test_csv_export_propagates_document_encoding_errors(self):
        source = (SOURCES / 'SharedPasswordEntryAdapter.swift').read_text()
        self.assertIn('exportCsv(document: try SharedEntryDocumentAdapter().encode(entries),', source)

    def test_throwing_storage_queries_use_objc_representable_object_results(self):
        source = (SOURCES / 'SharedPersistenceAdapter.swift').read_text()
        for name in ['exists', 'hasPending']:
            self.assertIn(f'func {name}() throws -> PersistenceFlag {{ PersistenceFlag(value: store.{name}()) }}', source)
            self.assertNotIn(f'func {name}() throws -> Bool', source)
            self.assertIn(f'(try? engine.{name}().value) ?? true', source)
        self.assertIn('func read() throws -> KotlinByteArray', source)
        self.assertIn('func writeAtomic(bytes: KotlinByteArray) throws', source)
        port = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/VaultPersistenceExecutor.kt').read_text()
        self.assertIn('@Throws(Exception::class) fun exists(): PersistenceFlag', port)
        self.assertIn('@Throws(Exception::class) fun hasPending(): PersistenceFlag', port)

    def test_a_multiline_closure_that_skips_an_entry_says_what_it_returns(self):
        """`'nil' is not compatible with closure result type 'PortableCard'` — the build's own words.

        Swift infers a multi-statement closure from its `return` statements rather than from the call
        site, so a `compactMap` body that ends in a non-optional value and also returns `nil` is
        rejected: the closure is inferred as `PortableCard`, not `PortableCard?`, and the `nil` fails.
        `ios/App/Sources/ComposeVaultHost.swift` hit this in `vaultState(at:)`, which is why the iOS
        build never got past compilation. Writing the result type is the whole fix.

        This is a text guard, not a compiler: it finds the shape that failed, not every failure. It
        exists so the next one is caught by this suite instead of by a twenty-minute device build.
        """
        offenders = []
        for path in sorted(SOURCES.rglob("*.swift")):
            lines = path.read_text(encoding="utf-8").split("\n")
            index = 0
            while index < len(lines):
                line = lines[index]
                index += 1
                match = re.search(r"\.(compactMap|flatMap)\s*\{\s*[^\{]*?\bin\s*$", line)
                if match is None:
                    continue
                signature = line.split("{", 1)[1]
                depth = line.count("{") - line.count("}")
                body = [line]
                while depth > 0 and index < len(lines):
                    body.append(lines[index])
                    depth += lines[index].count("{") - lines[index].count("}")
                    index += 1
                if len(body) > 1 and "return nil" in "\n".join(body) and "->" not in signature:
                    offenders.append(f"{path.relative_to(ROOT).as_posix()}:{index - len(body) + 1}")
        self.assertEqual([], offenders, "write the closure's result type, e.g. `{ index -> Card? in`")

    def test_the_two_fixed_closures_keep_their_result_types(self):
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertIn("let cards: [PortableCard] = indices.compactMap { index -> PortableCard? in", host)
        self.assertIn("summary.copyCandidates = store.entries.enumerated().compactMap "
                      "{ index, entry -> PortableHardwareCandidate? in", host)

    def test_kotlin_int_call_sites_do_not_mix_swift_int(self):
        """Kotlin `Int` exports to Swift as `Int32`; Swift `Int` does not mix with it.

        Build #213 reported "missing argument label 'from:' in call" at the card's countdown:
        `periodSeconds: Int32(entry.kind == .motp ? OtpTiming.shared.motpStepSeconds() : max(entry.period, 1))`
        — the ternary mixed Int32 (Kotlin `Int`) with Swift `Int` from `max(entry.period, 1)`, so no
        `Int32(_:)` was applicable and the call fell back to `Int32(from:)`. The countdown comparison
        had the same shape in `entry.period != OtpTiming.shared.periodSeconds()`. Widening both sides
        of the comparison and narrowing each ternary branch keeps the mix explicit. This guard finds
        the shapes the build rejected, not every possible mis-typed call.
        """
        host = (SOURCES / "ComposeVaultHost.swift").read_text(encoding="utf-8")
        self.assertNotIn("entry.period != OtpTiming.shared.periodSeconds()", host)
        # The custom-period comparison moved out of the host into VaultCardPolicy.showCountdown
        # (customPeriod); the host must not compare a period against OtpTiming directly again.
        self.assertNotIn("OtpTiming.shared.periodSeconds()", host)
        self.assertIn("VaultCardPolicy.shared.showCountdown(kind: kind, period: Int32(entry.period),", host)
        self.assertNotIn("Int32(entry.kind == .motp ? OtpTiming.shared.motpStepSeconds()", host)
        self.assertIn("periodSeconds: entry.kind == .motp ? Int32(OtpTiming.shared.motpStepSeconds()) : Int32(max(entry.period, 1)),", host)

    def test_the_ios_host_never_names_an_exported_enum_entry_swift_cannot_see(self):
        """`type 'NSObject' has no member 'copyFirst'` and `reference to member 'delete'` — xcodebuild.

        Two Kotlin enum entries cannot be named from Swift. `PasswordCopyRoute.COPY_FIRST` exports as
        a member of Objective-C's `copy` family, and `EntryModalEffect.DELETE` exports as `delete`,
        which is a C++ keyword the Objective-C++ framework header cannot offer. The first surfaced as
        *"type 'NSObject' has no member 'copyFirst'"* — the route came back with its type erased,
        because Swift had no name for the entry at all — and the second as *"reference to member
        'delete' cannot be resolved without a contextual type"*, which reads like a missing case
        rather than a missing name. Neither line had ever been compiled: pull requests run CodeQL
        only, so `ios.yml` compiles Swift for the first time on `master`, and both arrived in the
        2026-12-14 merge of #272.

        Both questions are answered in Kotlin now, so no entry name crosses the bridge.
        """
        host = (SOURCES / 'ComposeVaultHost.swift').read_text()
        self.assertIn('PasswordCopyPresentation.shared.copiesFirstValue(', host)
        self.assertNotIn('== .copyFirst', host)
        self.assertIn('switch plan.effectWord {', host)
        self.assertNotIn('case .pin, .counter, .thumbnail, .delete:', host)
        copy = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/'
                'PasswordCopyPresentation.kt').read_text()
        self.assertIn('fun copiesFirstValue(choiceCount: Int, allValuesEqual: Boolean): Boolean', copy)
        modal = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/'
                 'EntryModalPresentation.kt').read_text()
        self.assertIn('val effectWord: String get() = effect.name', modal)
