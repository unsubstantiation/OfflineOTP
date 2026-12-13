"""All card-display routes use the canonical common settings request, without fallback assembly."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
FOUNDATION = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'


class CardDisplayConvergenceTest(unittest.TestCase):
    def test_single_common_owner_selects_the_leaf_and_maps_all_fields(self):
        owners = []
        for directory in ('ui', 'ui-foundation', 'desktop-compose'):
            for path in (ROOT / directory / 'src').rglob('*.kt'):
                if 'Test' not in path.name and 'SharedCardLayoutDialog(' in path.read_text():
                    owners.append(path.name)
        self.assertEqual(['SettingsSurface.kt', 'SharedCardLayoutDialog.kt'], sorted(owners))
        source = (FOUNDATION / 'SettingsSurface.kt').read_text()
        for field in ('hideIssuer', 'showPreviousToken', 'tokenGroupSize', 'showIndividualCountdowns',
                      'labelDisplay', 'showThumbnails', 'labelSizeSp', 'highlightExpiringTokens', 'tapSingle',
                      'tapDouble', 'hideGlobalTimeout', 'tapToRevealTimeoutSeconds', 'thumbnailSizeDp',
                      'focusSearchOnStart', 'minimizeOnCopy'):
            self.assertIn('surface.current.' + field, source)
        self.assertIn('onSaveSelection = surface::save', source)
        self.assertIn('if (!active || busy) return', source)
        self.assertIn('selection.copy(minimizeOnCopy = current.minimizeOnCopy)', source)

    def test_all_adapters_use_complete_selection_not_legacy_save_variants(self):
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        portable = (FOUNDATION / 'SharedPortableSurface.kt').read_text()
        android = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        for source in (desktop, portable, android):
            self.assertIn('SettingsSurface.CardDisplay(', source)
            for fallback in ('onSaveAppearance =', 'onSaveDisplay =', 'onSaveCardDisplay =',
                             'onSaveFullDisplay =', 'onSaveCompleteDisplay ='):
                self.assertNotIn(fallback, source)
        self.assertIn('current = layoutRequest.displaySelection', desktop)
        self.assertIn('presenter::setDisplaySelection', desktop)
        self.assertIn('allowDefaultGrouping = false', portable)
        self.assertIn('allowDefaultGrouping = false', android)
        self.assertIn('surface.save(selection)', android)
        self.assertFalse((ROOT / 'ui/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/CardLayoutDialog.kt').exists())

    def test_portable_stages_every_complete_field_before_native_confirm(self):
        source = (FOUNDATION / 'SharedPortableSurface.kt').read_text().split('"cardLayout" ->', 1)[1].split('"usedTokensNotice" ->', 1)[0]
        for field in ('layout', 'hideIssuer', 'showPreviousToken', 'tokenGroupSize', 'showIndividualTimeouts',
                      'labelDisplay', 'showThumbnails', 'labelSizeSp', 'highlightToken', 'tapSingle', 'tapDouble',
                      'hideGlobalTimeout', 'tapToRevealTimeoutSeconds', 'thumbnailSizeDp', 'focusSearchOnStart'):
            self.assertIn('surfaceActions.change("' + field + '"', source)
        self.assertLess(source.index('surfaceActions.change("focusSearchOnStart"'), source.index('confirm()'))
        self.assertNotIn('surfaceActions.change("minimizeOnCopy"', source)
