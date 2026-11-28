"""Full-vault OpenPGP backups are retired; credential/key/message engines are retained."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]


class NoOpenPgpVaultBackupTest(unittest.TestCase):
    def test_production_sources_have_no_retired_backup_entry_points(self):
        forbidden = ('OpenPgpBackupCodec', 'DesktopOpenPgpExport', 'DesktopOpenPgpImport',
                     'OpenPgpKeyFileBackupTask', 'OpenPgpKeyFileRestoreTask', 'PGPBackupTask',
                     'PGPRestoreTask', 'OpenPgpExportDialog', 'OpenPgpImportDialog',
                     'exportOpenPgpBackup', 'restoreOpenPgpBackup', 'previewOpenPgpBackupCount',
                     'automaticOpenPgpEncoder', 'sealSignedRecipients', 'configureRecipients',
                     'onExportOpenPgp', 'onImportOpenPgp')
        for base in ('app/src/main', 'core/src/main', 'desktop/src/main', 'desktop-compose/src/main',
                     'ui/src', 'ui-model/src/jvmHostMain', 'ui-foundation/src', 'ios/App/Sources', 'ios/Sources'):
            for path in (ROOT / base).rglob('*'):
                if path.suffix not in ('.kt', '.swift'):
                    continue
                text = path.read_text()
                for symbol in forbidden:
                    self.assertNotIn(symbol, text, f'{path.relative_to(ROOT)} retains {symbol}')

    def test_automatic_form_only_offers_password_exports_and_vault_copies(self):
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/AutomaticBackupDialog.kt').read_text()
        for required in ('onEnableSnapshots', 'onEnable(folder, password, confirmation', 'onDisable', 'onRunNow'):
            self.assertIn(required, form)
        self.assertNotIn('OpenPgp', form)
        self.assertNotIn('signing', form.lower())
        for source in ('desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopAutomaticBackup.kt',
                       'ios/App/Sources/SessionAutomaticBackup.swift'):
            text = (ROOT / source).read_text()
            for forbidden in ('sealRecipients', 'signingKey', '"pgp"'):
                self.assertNotIn(forbidden, text)

    def test_backup_provider_dependency_and_preferences_are_removed(self):
        self.assertNotIn('openpgp-api', (ROOT / 'app/build.gradle').read_text())
        for path in (ROOT / 'app/src/main/res/xml').glob('*.xml'):
            for node in ET.parse(path).iter():
                for value in node.attrib.values():
                    self.assertNotIn('settings_key_openpgp', value)
        constants = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/Constants.kt').read_text()
        self.assertNotIn('BACKUP_FILENAME_PGP', constants)
        self.assertNotIn('INTENT_BACKUP_SAVE_DOCUMENT_PGP', constants)

    def test_message_engines_and_signing_capability_remain(self):
        ports = (ROOT / 'core/src/main/kotlin/com/fairuniversal/offlineotp/Utilities/OpenPgpPort.kt').read_text()
        for required in ('interface OpenPgpPort', 'fun encrypt(', 'fun decrypt(', 'interface OpenPgpSigningPort', 'fun encryptSigned('):
            self.assertIn(required, ports)
        swift = (ROOT / 'ios/Sources/OfflineOTPKit/OpenPgp.swift').read_text()
        for required in ('protocol OpenPgpPort', 'struct RustOpenPgpPort', 'offlineotp_openpgp.encrypt', 'offlineotp_openpgp.decrypt'):
            self.assertIn(required, swift)
        for path in ('app/src/main/kotlin/com/fairuniversal/offlineotp/openpgp/RpgpOpenPgpPort.kt',
                     'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/openpgp/RpgpOpenPgpPort.kt',
                     'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/openpgp/PgpainlessOpenPgpPort.kt'):
            self.assertTrue((ROOT / path).is_file())

    def test_active_backup_guides_describe_retirement_not_available_pgp_workflows(self):
        guides = ('docs/automatic-backups.md', 'docs/portable-automatic-backup.md',
                  'docs/full-backup-restore.md', 'docs/ui-feature-access.md',
                  'docs/ios-kotlin-cutover.md', 'docs/shared-code-migration.md',
                  'docs/shared-migration-release.md', 'docs/portable-restore-workflow.md')
        obsolete = ('password/OpenPGP export choices', 'Both hosts now also expose an **OpenPGP**',
                    'OpenPGP backups remain a separate restore action',
                    'A restored signed configuration is paused', 'signing reload',
                    'Automatic signing uses session-only private credentials',
                    'including paused\nsession-signing requirements',
                    'public-recipient uniqueness/size', 'no signing downgrade',
                    'signing secrets remain session-only', 'successful OpenPGP backup output',
                    'separately confirmed OpenPGP/import transactions')
        for guide in guides:
            text = (ROOT / guide).read_text()
            for claim in obsolete:
                self.assertNotIn(claim, text, guide)
        automatic = (ROOT / 'docs/automatic-backups.md').read_text()
        for required in ('version-2 OpenPGP', 'rejected visibly', 'explicit forgetting',
                         'no conversion or migration support', 'left untouched',
                         'Password-encrypted exports', 'Full saved vault file copies',
                         'No locked-vault automatic backup'):
            self.assertIn(required, automatic)
        shared = (ROOT / 'docs/portable-automatic-backup.md').read_text()
        self.assertIn('Version-2 OpenPGP configurations are\n  rejected', shared)

    def test_backend_errors_do_not_suggest_removed_backup_or_provider_routes(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/openpgp/RpgpOpenPgpPort.kt').read_text()
        swift = (ROOT / 'ios/Sources/OfflineOTPKit/OpenPgp.swift').read_text()
        self.assertNotIn('Use the OpenKeychain provider path', android)
        self.assertNotIn('or restore via password backup', swift)
        self.assertNotIn('offering a backup or restore', swift)
