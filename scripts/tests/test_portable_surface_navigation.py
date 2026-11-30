"""Live host routing guard; shared behavior is exercised by Kotlin tests."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class PortableSurfaceNavigationTest(unittest.TestCase):
    def test_operation_form_definitions_and_tag_projection_are_deleted_from_swift(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for method in ['passwordChange(draft:', 'biometricEnable(draft:', 'restore(draft:',
                       'fairEmailImport(draft:', 'pin(entryIndex:', 'counter(draft:',
                       'backupExport(draft:', 'tags(entryTags:', 'linkImport(link:',
                       'artwork(selected:', 'thunderbirdImport(previewCount:', 'storage(directory:',
                       'deleteEntry(issuer:']:
            self.assertIn('operationSurfaces.' + method, host)
        for title in ['Change vault password', 'Enable quick unlock', 'Restore encrypted backup',
                      'Import FairEmail backup', 'Enter mOTP PIN', 'Set HOTP counter',
                      'Back up or export vault', 'Tags', 'Import otpauth:// link', 'Choose artwork',
                      'Import Thunderbird CSV', 'Storage location', 'Delete account?']:
            self.assertNotIn('title: "' + title + '"', host)
        self.assertNotIn('var counts: [String: Int]', host)

    def test_settings_and_tool_builders_are_deleted_not_wrapped(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for retired in ['func settingsSurface()', 'func backupSurface()', 'func unifiedToolGroups()',
                        'PortableToolItem(', 'title: "Backups and links"']:
            self.assertNotIn(retired, host)
        for call in ['settingsSurfaces.settings(state: settingsSnapshot())',
                     'settingsSurfaces.backups(appendDateTime:',
                     'settingsSurfaces.toolGroups(state: settingsSnapshot()']:
            self.assertIn(call, host)

    def test_replaced_dialog_definitions_do_not_remain_in_swift(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for method in ['passwordImportChoice(previewCount:', 'tokenUsageNotice(dontShowAgain:',
                       'searchFields(selected:', 'sortEntries(selected:', 'searchSelection(raw:',
                       'cardDisplay(current:', 'autoLock(currentSeconds:', 'about(']:
            self.assertIn('preferenceSurfaces.' + method, host)
        for retired in ['title: "Import passwords"', 'title: "Token usage"',
                        'title: "Search fields"', 'title: "Sort entries"',
                        '"Select at least one search field."', 'title: "Card layout"',
                        'title: "Auto-lock after inactivity"', 'title: "About OfflineOTP"']:
            self.assertNotIn(retired, host)
        self.assertIn('guard !selection.isEmpty else { return preferenceSurfaces.searchSelectionError }', host)


    def test_form_change_decisions_are_shared_not_duplicated_in_swift(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        change = host.split('    func change(key:', 1)[1].split('    func action(key:', 1)[0]
        self.assertIn('controller.change(field: key, value: value, active: active, hardwareBusy: hardwareBusy)', change)
        self.assertIn('change.invalidateCredentialWork', change)
        self.assertIn('change.replacesSelection', change)
        self.assertNotIn('surfaceKey ==', change)
        self.assertNotIn('value.split', change)
        self.assertNotIn('draft[key] = value', change)
        self.assertIn('get { controller.draftSnapshot() }', host)
        self.assertIn('set { controller.replaceDraft(values: newValue) }', host)
        self.assertNotIn('private var draft: [String: String] =', host)

    def test_apple_navigation_uses_shared_state_and_effect_plan_before_publication(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('private let controller = PortableVaultController()', host)
        self.assertIn('private var surfaceNavigation: PortableSurfaceNavigation { controller.navigation }', host)
        self.assertNotIn('surfaceEpoch = store.generation', host)
        self.assertNotIn('surfaceKey = key', host)
        opening = host.split('private func openSurface(', 1)[1].split('func closeSurface()', 1)[0]
        closing = host.split('func closeSurface()', 1)[1].split('\n    }', 1)[0]
        self.assertIn('surfaceNavigation.cleanup(nextKey: key, dismissing: false)', opening)
        self.assertIn('surfaceNavigation.cleanup(nextKey: "", dismissing: true)', closing)
        for name in ['cancelRestore', 'clearBackupSecrets', 'cancelHardware']:
            self.assertIn('cleanup.' + name, opening)
            self.assertIn('cleanup.' + name, closing)
        for name in ['cancelMigrationImport', 'clearLinScpImport', 'clearPendingImport']:
            self.assertIn('cleanup.' + name, closing)
        self.assertLess(opening.index('hardwareWriter.cancel()'), opening.index('controller.open('))
        self.assertLess(closing.index('store.cancelMigrationImport()'), closing.index('controller.close()'))
        self.assertIn('nativeRequestID = UUID()', opening)
        self.assertIn('nativeRequestID = UUID()', closing)
