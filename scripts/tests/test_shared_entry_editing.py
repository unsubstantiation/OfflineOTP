"""Caller ownership ratchets. Not evidence of Apple SDK compilation or runtime behavior."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'ios/App/Sources'
DOMAIN = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'


class SharedEntryEditingTest(unittest.TestCase):
    def test_live_ios_form_and_metadata_operations_do_not_use_legacy_builder(self):
        host = (APP / 'ComposeVaultHost.swift').read_text()
        for operation in ('submit(', 'preservingMetadata('):
            self.assertIn('SharedEntryDraftAdapter.' + operation, host)
            self.assertNotIn('EntryDraft.' + operation, host)
        adapter = (APP / 'SharedEntryDraftAdapter.swift').read_text()
        self.assertIn('static var offerableKinds: [EntryKind] { EntryDraftCodec().offerableKinds()', adapter)
        self.assertIn('EntryDraftCodec().submit(', adapter)
        self.assertIn('controller.completeEntry(', host)
        self.assertIn('EntryDraftCodec().preservingMetadata(', adapter)
        self.assertNotIn('EntryDraft.create(', adapter)
        self.assertNotIn('EntryDraft.preservingMetadata(', adapter)
        self.assertNotIn('Base32.', adapter)
        self.assertNotIn('SshKeyMaterial.encode', adapter)
        # No expression constructs usage numbers in Swift after conversion.
        self.assertNotIn('setUsedFrequency(', adapter)

    def test_live_ios_usage_and_import_stamps_use_shared_complete_record_mutation(self):
        store = (APP / 'VaultStore.swift').read_text()
        self.assertIn('SharedEntryMutationAdapter.recordUse(', store)
        self.assertIn('SharedEntryMutationAdapter.markImported(', store)
        for legacy in ('EntryUsage.recordUse(', 'EntryUsage.advanceHotp(', 'EntryUsage.markImported('):
            self.assertNotIn(legacy, store)
        adapter = (APP / 'SharedEntryMutationAdapter.swift').read_text()
        self.assertIn('EntryMutationCodec().recordUse(', adapter)
        self.assertIn('EntryMutationCodec().markImported(', adapter)
        self.assertIn('documents.decode(json)', adapter)
        # Existing generation checks and persistence-before-publication remain in the host.
        self.assertIn('return commit(proposed)', store)
        self.assertIn('guard isUnlocked, !key.isEmpty', store)

    def test_shared_record_editors_stay_platform_free_and_secret_redacted(self):
        for name in ('EntryDraftCodec.kt', 'EntryMutationCodec.kt'):
            text = (DOMAIN / name).read_text()
            for forbidden in ('import java.', 'import platform.', 'import android.', 'printStackTrace', 'println('):
                self.assertNotIn(forbidden, text)
            self.assertIn('(redacted)', text)
            self.assertIn('destroy()', text)
        self.assertTrue((ROOT / 'shared-domain/src/commonTest/kotlin/com/fairuniversal/offlineotp/domain/EntryEditingTest.kt').exists())


class SharedRecordPatchOwnershipTest(unittest.TestCase):
    def test_live_metadata_patches_use_complete_shared_candidates(self):
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        for call in ('setThumbnail(proposed[index], name: name)',
                     'setDetailsVisible(current, visible: true)', 'setDetailsVisible(current, visible: false)'):
            self.assertIn('SharedEntryMutationAdapter.' + call, store)
        self.assertNotIn('public func setTags(', store)
        self.assertNotIn('proposed[index].setThumbnail(', store)
        self.assertNotIn('proposed[index].setDetailsVisible(', store)
        conceal = store.split('public func setDetailsVisible(at index:', 1)[1].split('/// Re-masks', 1)[0]
        self.assertLess(conceal.index('sessionVisibility[current] = false'),
                        conceal.index('SharedEntryMutationAdapter.setDetailsVisible(current, visible: false)'))
        self.assertIn('entries[index] = concealed', conceal)
        adapter = (ROOT / 'ios/App/Sources/SharedEntryMutationAdapter.swift').read_text()
        self.assertIn('ThumbnailCatalog.shared.resolveName(issuer: entry.issuer)', adapter)
        self.assertIn('ThumbnailCatalog.shared.names.contains(name)', adapter)

    def test_live_replacement_has_one_shared_merge_authority(self):
        store = (APP / 'VaultStore.swift').read_text()
        host = (APP / 'ComposeVaultHost.swift').read_text()
        self.assertIn('SharedEntryMutationAdapter.replacing(entries[index], with: entry)', store)
        self.assertNotIn('.preserveExtensionFields(from:', store)
        self.assertNotIn('.preserveExtensionFields(from:', host)
        policy = (DOMAIN / 'EntryMutationCodec.kt').read_text()
        self.assertIn('original.entries.single().extensionFieldsJson()', policy)
        self.assertIn('finally { original.destroy() }', policy)

    def test_all_live_email_assembly_uses_shared_factory(self):
        store = (APP / 'VaultStore.swift').read_text()
        host = (APP / 'ComposeVaultHost.swift').read_text()
        self.assertNotIn('Entry.email(account:', store)
        self.assertNotIn('Entry.email(account:', host)
        self.assertEqual(1, store.count('SharedEntryDraftAdapter.email(account:'))
        self.assertEqual(1, host.count('SharedEntryDraftAdapter.email(account:'))
        adapter = (APP / 'SharedEntryDraftAdapter.swift').read_text()
        self.assertIn('EntryDraftCodec().email(accountJson:', adapter)
        self.assertNotIn('EmailMaterial.encode(', adapter)
        codec = (DOMAIN / 'EntryDraftCodec.kt').read_text()
        self.assertIn('CredentialMaterialCodec().emailValid(bytes)', codec)
        self.assertIn('finally { bytes.fill(0) }', codec)
