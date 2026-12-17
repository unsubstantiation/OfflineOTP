"""One card-display default table: every host's fresh vault resolves to the same card.

The renderer was never duplicated — Android, the desktop and the iPhone mount the same
`SharedVaultEntryCard` — but each host kept its own fallback for the same stored preference, so a
vault nobody had configured looked like two different apps: 18 sp labels against the theme's 20/13,
46 dp artwork against 40 dp, per-card countdowns off against on, and a single tap that did nothing
against one that revealed the code.

`PortableCardDisplayDefaults` (the phone's shipped values) is now the only statement of those
numbers: Android's controller and the desktop's host both pass their stored
`PortableCardDisplaySelection` through `VaultAppearance.from`, and the desktop's `saved*()`
fallbacks return the table instead of their own literals. These checks keep it that way — they are
the source-level half of the equality `VaultAppearanceDefaultsTest` and
`DesktopFreshVaultAppearanceTest` assert at runtime.
"""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'
DEFAULTS = CONTRACT / 'PortableCardDisplayDefaults.kt'
PRESENTATION = CONTRACT / 'PortablePresentation.kt'
UI_MODEL = ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
STATE = UI_MODEL / 'VaultUiState.kt'
PRESENTER = UI_MODEL / 'VaultPresenter.kt'
ANDROID_CONTROLLER = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt'
ANDROID_SETTINGS = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Settings.kt'
ANDROID_RESOURCES = ROOT / 'app/src/main/res/values/settings.xml'
DESKTOP_CONTROLLER = ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/VaultController.kt'
DESKTOP_LAYOUT = ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopLayoutSettings.kt'
DESKTOP_HOST = ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt'
COMPONENTS = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt'


def body(source: str, signature: str) -> str:
    """The text of one function, from its signature to its closing brace at column 0."""
    start = source.index(signature)
    end = source.index('\n    }\n', start)
    return source[start:end]


class CardDisplayDefaultsTest(unittest.TestCase):
    def test_the_table_states_the_phones_shipped_values_once(self):
        source = DEFAULTS.read_text()
        self.assertIn('object PortableCardDisplayDefaults', source)
        for line in ('const val labelSizeSp: Int = 18',
                     'const val thumbnailSizeDp: Int = 46',
                     'const val showIndividualCountdowns: Boolean = false',
                     'const val tokenGroupSize: Int = 3',
                     'val tapSingle: PortableTapMode = PortableTapMode.NOTHING',
                     'val tapDouble: PortableTapMode = PortableTapMode.NOTHING',
                     'val labelDisplay: PortableLabelDisplay = PortableLabelDisplay.TRUNCATE',
                     'val layout: PortableCardLayout = PortableCardLayout.DEFAULT'):
            self.assertIn(line, source)
        self.assertIn('fun selection(): PortableCardDisplaySelection', source)

    def test_the_phone_resources_and_getters_agree_with_the_table(self):
        resources = ANDROID_RESOURCES.read_text()
        for name, value in (('settings_default_label_size', '18'),
                            ('settings_default_thumbnail_size', '46dp'),
                            ('settings_default_tap_single', 'nothing'),
                            ('settings_default_tap_double', 'nothing'),
                            ('settings_default_card_layout', 'default'),
                            ('settings_default_label_display', 'truncate')):
            self.assertRegex(resources, r'name="%s"[^>]*>%s<' % (re.escape(name), re.escape(value)))
        settings = ANDROID_SETTINGS.read_text()
        for signature, fallback in (('open fun isShowIndividualTimeoutsEnabled(): Boolean {', 'false'),
                                    ('open fun isHighlightTokenOptionEnabled(): Boolean {', 'true'),
                                    ('open fun isHideGlobalTimeoutEnabled(): Boolean {', 'false'),
                                    ('open fun isFocusSearchOnStartEnabled(): Boolean {', 'false'),
                                    ('open fun isHideIssuerEnabled(): Boolean {', 'false'),
                                    ('open fun getShowPrevToken(): Boolean {', 'true')):
            self.assertIn('getBoolean(%s, %s)' % (
                re.search(r'R\.string\.settings_key_\w+', settings[settings.index(signature):]).group(0),
                fallback), settings[settings.index(signature):])

    def test_the_appearance_holds_no_default_of_its_own(self):
        source = STATE.read_text()
        appearance = source[source.index('data class VaultAppearance('):source.index(') {', source.index('data class VaultAppearance('))]
        for field in ('showThumbnails', 'cardLayout', 'labelSizeSp', 'thumbnailSizeDp', 'labelDisplay',
                      'groupTokens', 'tokenGroupSize', 'showIssuer', 'showPreviousToken',
                      'showIndividualCountdowns', 'hideGlobalTimeout', 'focusSearchOnStart', 'expiringSeconds'):
            declared = re.search(r'val %s: [^=]+ = ([^,\n]+)' % field, appearance)
            self.assertIsNotNone(declared, field)
            self.assertIn('PortableCardDisplayDefaults', declared.group(1) + ' ', field)
        # The old private literals: 42 dp artwork and a countdown that was on for every card.
        self.assertNotIn('42f', appearance)
        self.assertNotIn('thumbnailSizeDp: Float = 40f', appearance)

    def test_one_mapper_turns_a_selection_into_the_appearance(self):
        source = STATE.read_text()
        self.assertIn('fun from(selection: PortableCardDisplaySelection, showControls: Boolean = true): VaultAppearance', source)
        self.assertIn('labelSizeSp = PortableTapMode.normalizeLabelSizeSp(selection.labelSizeSp).takeIf { it > 0 }', source)
        self.assertIn('?: PortableCardDisplayDefaults.thumbnailSizeDp', source)
        self.assertIn('hideCountdownWhenMasked = selection.tapSingle == PortableTapMode.REVEAL ||', source)
        self.assertIn('expiringSeconds = OtpTiming.expiringSeconds(selection.highlightExpiringTokens)', source)
        # The presenter applies a selection through that one mapper, not a second field list.
        presenter = PRESENTER.read_text()
        selection_writer = body(presenter, 'fun setDisplaySelection(selection: PortableCardDisplaySelection)')
        self.assertIn('appearance = VaultAppearance.from(selection, showControls = appearance.showControls)', selection_writer)
        self.assertIn('tapToRevealTimeoutSeconds = normalizedRevealTimeout', selection_writer)
        self.assertNotIn('appearance.copy(', selection_writer)
        # The presenter's pre-seed gestures are the table too: `REVEAL` here was the desktop's own
        # default, and a host that forgot to apply a selection revealed codes on a tap the phone
        # ignores.
        self.assertIn('var tapSingle: PortableTapMode = PortableCardDisplayDefaults.tapSingle', presenter)
        self.assertIn('var tapDouble: PortableTapMode = PortableCardDisplayDefaults.tapDouble', presenter)

    def test_the_android_host_passes_its_stored_selection_through_the_mapper(self):
        source = ANDROID_CONTROLLER.read_text()
        appearance = body(source, 'fun composeAppearance(): VaultAppearance')
        self.assertIn('VaultAppearance.from(settings.currentCardDisplaySelection(context), showControls = true)', appearance)
        for hand_assembled in ('showIndividualCountdowns = settings.', 'labelSizeSp = settings.',
                               'thumbnailSizeDp = (settings.getThumbnailSize()',
                               'hideCountdownWhenMasked = settings.getTapToReveal()'):
            self.assertNotIn(hand_assembled, appearance)

    def test_the_desktop_host_passes_its_stored_selection_through_the_mapper(self):
        source = DESKTOP_HOST.read_text()
        self.assertIn('val storedDisplay = remember(vault) { layoutSettings.storedSelection() }', source)
        self.assertIn('appearance = VaultAppearance.from(storedDisplay),', source)
        self.assertIn('it.setDisplaySelection(storedDisplay)', source)
        self.assertIn('presenter.setDisplaySelection(layoutSettings.storedSelection())', source)
        # The fifteen positional arguments the desktop used to push after construction are gone.
        self.assertNotIn('presenter.setDisplaySettings(', source)
        self.assertNotIn('controller.savedLabelSizeSp(),', source)
        self.assertIn('fun storedSelection(): PortableCardDisplaySelection = read()', DESKTOP_LAYOUT.read_text())

    def test_the_desktop_fallbacks_are_the_table_not_their_own_literals(self):
        source = DESKTOP_CONTROLLER.read_text()
        for signature in ('fun savedTapSingle()', 'fun savedTapDouble()', 'fun savedShowIndividualTimeouts()',
                          'fun savedLabelSizeSp()', 'fun savedShowThumbnails()', 'fun savedShowPreviousToken()',
                          'fun savedHighlightToken()', 'fun savedHideGlobalTimeout()', 'fun savedHideIssuer()',
                          'fun savedFocusSearchOnStart()', 'fun savedMinimizeOnCopy()',
                          'fun savedTapToRevealTimeoutSeconds()', 'fun savedCardLayout()', 'fun savedLabelDisplay()'):
            self.assertIn('PortableCardDisplayDefaults', body(source, signature), signature)
        # No stored-default literal left for the fields that drifted, and no `0` label size.
        self.assertNotIn('"REVEAL"', body(source, 'fun savedTapSingle()'))
        self.assertNotIn('"true"', body(source, 'fun savedShowIndividualTimeouts()'))
        self.assertNotIn('UI_LABEL_SIZE_SP,\n                0', body(source, 'fun savedLabelSizeSp()'))
        self.assertIn('defaultLabelDisplay()', body(source, 'fun savedLabelDisplay()'))

    def test_no_renderer_keeps_its_own_thumbnail_or_tap_default(self):
        components = COMPONENTS.read_text()
        self.assertIn('thumbnailSizeDp: Float = PortableCardDisplayDefaults.thumbnailSizeDp.toFloat(),', components)
        self.assertNotIn('thumbnailSizeDp: Float = 38f', components)
        layout = PRESENTATION.read_text()
        self.assertIn('DEFAULT -> PortableCardDisplayDefaults.thumbnailSizeDp.toFloat()', layout)
        self.assertNotIn('DEFAULT -> 40f', layout)

    def test_the_runtime_equality_of_both_hosts_is_guarded(self):
        # Both hosts' fresh frames are compared to the shared default in the JVM suites; the phone's
        # side runs through `AndroidVaultController.composeAppearance()` checked above.
        shared = (ROOT / 'ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultAppearanceDefaultsTest.kt').read_text()
        self.assertIn('assertEquals(VaultAppearance(), VaultAppearance.from(PortableCardDisplayDefaults.selection()))', shared)
        desktop = (ROOT / 'desktop/src/test/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopFreshVaultAppearanceTest.kt').read_text()
        self.assertIn('VaultAppearance.from(stored)', desktop)
        self.assertIn('DesktopLayoutSettings.from(state, controller).storedSelection()', desktop)


if __name__ == '__main__':
    unittest.main()
