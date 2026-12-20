"""Tag editor retirement checks. Source assertions do not substitute for native builds."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
COMMON = ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault'
CONTRACT = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class TagEditorRetirementTest(unittest.TestCase):
    def test_no_tag_editor_leaf_callbacks_or_portable_route_remain(self):
        self.assertFalse((COMMON / 'TagsDialog.kt').exists())
        for name in ('SharedManualEntryDialog.kt', 'SharedPasswordEntryDialog.kt', 'SharedEmailEditDialog.kt',
                     'SharedEmailAccountDialog.kt', 'EntryEditorSurface.kt', 'EmailEditorSurface.kt', 'SharedEntryEditorDialog.kt'):
            source = (COMMON / name).read_text()
            self.assertNotIn('onManageTags', source, name)
            self.assertNotIn('strings.tagsField', source, name)
        for name, retired in (
                ('PortableVaultController.kt', ('fun tagsSurface(', 'fun beginTags(', 'fun completeTags(', 'class PortableTagsRequest')),
                ('VaultOperationSurfaces.kt', ('fun tags(', 'action("tags",', 'field("tags",', 'row("tags",', 'PortableRow("tags",')),
                ('VaultSurfaceKeys.kt', ('TAG_EDIT',)),
                ('PortableEntryActionKind.kt', ('TAGS',))):
            source = (CONTRACT / name).read_text()
            for text in retired:
                self.assertNotIn(text, source, name)
        self.assertNotIn('"tagEdit" ->', (COMMON / 'SharedPortableSurface.kt').read_text())

    def test_platforms_have_no_native_tag_editor_or_write_capability(self):
        for filename in (
                'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt',
                'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt',
                'ios/App/Sources/ComposeVaultHost.swift'):
            source = (ROOT / filename).read_text()
            for retired in ('onManageTags', 'openTagsDialog(', 'TagsComposeView(', 'entryActions.openTags(',
                            'controller.tagsSurface(', 'controller.beginTags(', 'case "tagEdit":'):
                self.assertNotIn(retired, source, filename)
        for filename in (
                'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryMutationCodec.kt',
                'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryCommitAdmission.kt',
                'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultSessionState.kt',
                'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/EntryEditor.kt',
                'ios/App/Sources/SharedEntryMutationAdapter.swift', 'ios/App/Sources/VaultStore.swift'):
            source = (ROOT / filename).read_text()
            self.assertNotIn('fun setTags(', source, filename)
            self.assertNotIn('func setTags(', source, filename)

    def test_screen_filters_and_shared_list_policy_have_no_tag_state(self):
        files = {
            'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryListPolicy.kt':
                ('compareTag', 'matchesTags', 'tagCounts', 'includeUntagged', 'tagFunctionality'),
            'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultUiState.kt':
                ('VaultTagChip', 'VaultFilterCombination', 'selectedTags', 'hasTagFilter'),
            'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt':
                ('fun SharedVaultTagChip', 'fun SharedVaultTagBar', 'tagContent'),
            'ios/Sources/OfflineOTPKit/EntryListVocabulary.swift':
                ('TagFunctionality', 'EntryTagFilter', 'selectedTags', 'includeUntagged'),
        }
        for filename, retired_names in files.items():
            source = (ROOT / filename).read_text()
            for retired in retired_names:
                self.assertNotIn(retired, source, filename)
        self.assertFalse((ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/TagsAdapter.kt').exists())
        portable = (CONTRACT / 'PortablePresentation.kt').read_text().split('data class PortableVaultState(', 1)[1]
        portable = portable.split('/** One row in a portable dialog.', 1)[0]
        for retired in ('val tags:', 'includeUntagged', 'tagFunctionality', 'untaggedCount'):
            self.assertNotIn(retired, portable)

    def test_shared_metadata_drafts_and_provisioning_have_no_tag_api(self):
        domain = ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain'
        for name in ('EntryMetadata.kt', 'EntryModelCodec.kt', 'EntryDraftCodec.kt',
                     'PasswordEntryCodec.kt', 'EmailEntryCodec.kt', 'PortableOtp.kt',
                     'ProvisioningCodec.kt', 'ProvisioningEntryCodec.kt'):
            source = (domain / name).read_text()
            for retired in ('val tags', 'tags: List', 'metadata.tags', 'cleanedTags',
                            'MAX_TAG', 'TOO_MANY_TAGS', '"tags"'):
                self.assertNotIn(retired, source, name)
        pin_limit = (domain / 'OtpInputLimits.kt').read_text()
        # The PIN bound is one value: the OTP input limits alias the portable input limits, where
        # the number itself lives.
        self.assertIn('const val MAX_PIN_CHARS = PortableInputLimits.MAX_PIN_CHARS', pin_limit)
        self.assertIn('const val MAX_PIN_CHARS = 128', (domain / 'PortableInputLimits.kt').read_text())
        for name in ('EntryRecord.kt', 'OtpEngine.kt', 'EntryMutationCodec.kt', 'EntryCommitAdmission.kt'):
            source = (domain / name).read_text()
            self.assertIn('OtpInputLimits.MAX_PIN_CHARS', source, name)
            self.assertNotIn('EntryMetadata.MAX_TAG_CHARS', source, name)

    def test_entry_forms_cards_and_native_adapters_carry_no_tags(self):
        filenames = (
            'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/Entry.kt',
            'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/EntryDraft.kt',
            'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/Database/EntryList.kt',
            'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt',
            'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/PasswordEntryInput.kt',
            'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/EmailEntryInput.kt',
            'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortablePresentation.kt',
            'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt',
            'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/VaultRenderContract.kt',
            'ios/Sources/OfflineOTPKit/Entry.swift',
            'ios/App/Sources/SharedEntryDocumentAdapter.swift',
            'ios/App/Sources/ComposeVaultHost.swift',
        )
        for filename in filenames:
            source = (ROOT / filename).read_text()
            for retired in ('getTags(', 'setTags(', '.tags', 'val tags:', 'var tags:', 'tags: List', 'tags: [String]'):
                self.assertNotIn(retired, source, filename)
        components = (COMMON / 'SharedVaultComponents.kt').read_text()
        self.assertNotIn('inlineTagsSummary', components)
        self.assertNotIn('pillTags', components)


if __name__ == '__main__':
    unittest.main()
