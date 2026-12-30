"""Live host routing guard; shared behavior is exercised by Kotlin tests."""
from pathlib import Path
import unittest

from host_sources import read_portable_surface_chain

ROOT = Path(__file__).resolve().parents[2]


class PortableSurfaceNavigationTest(unittest.TestCase):
    def test_operation_form_definitions_and_tag_projection_are_deleted_from_swift(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for method in ['fairEmailImport(draft:',
                       'thunderbirdImport(previewCount:', 'storage(directory:']:
            self.assertIn('operationSurfaces.' + method, host)
        self.assertIn('payloadImport.surface(link:', host)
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
        for method in ['passwordImportChoice(previewCount:',
                       'cardDisplay(current:', 'about(']:
            self.assertIn('preferenceSurfaces.' + method, host)
        for retired in ['title: "Import passwords"', 'title: "Token usage"',
                        'title: "Search fields"', 'title: "Sort entries"',
                        '"Select at least one search field."', 'title: "Card layout"',
                        'title: "Auto-lock after inactivity"', 'title: "About OfflineOTP"']:
            self.assertNotIn(retired, host)
        self.assertIn('controller.searchSurface(currentSelected:', host)
        self.assertIn('controller.beginPreferences(', host)


    def test_password_create_and_edit_share_controller_lifecycle_and_no_native_submit_fallback(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func submitPasswordEntry()', 1)[1].split('private func submitEmailEdit()', 1)[0]
        for marker in ['controller.beginPasswordEntry(', 'request.takeFields()', 'controller.completePasswordEntry(',
                       'SharedPasswordEntryAdapter.edit(entry, draft: fields,', 'store.addPasswordEntry(', 'guard completion.accepted']:
            self.assertIn(marker, submit)
        for retired in ['draft[', 'Password added.', 'Password entry updated.', 'split(whereSeparator:']:
            self.assertNotIn(retired, submit)
        for retired in ['private func savePasswordCreate()', 'private func savePasswordEdit()', 'private func passwordCreateSurface()']:
            self.assertNotIn(retired, host)
        self.assertIn('operationSurfaces.passwordCreate(draft: draft, catalog:', host)
        picker = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPasswordEntryDialog.kt').read_text()
        self.assertIn('confirmEnabled = !busy && !pickingThumbnail', picker)
        self.assertIn('if (busy) ForestText(text = strings.saving)', picker)

    def test_general_editor_uses_common_submit_and_domain_blank_field_rules(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        block = host.split('private func submitEntry()', 1)[1].split('private func surfaceAction(', 1)[0]
        for marker in ('controller.beginEntry(', 'request.takeFields()', 'SharedEntryDraftAdapter.submit(',
                       'controller.completeEntry(', 'guard completion.accepted',
                       'entry?.compact() == openedFields && openedGeneration == store.generation',
                       'entry.map { store.isRevealed($0) } ?? false',
                       'existingKind: entry?.kind?.rawValue'):
            self.assertIn(marker, block)
        for retired in ('draft[', 'changingType', 'resolvedSecret', 'let privateKey:', 'Only OTP types', 'Entry saved.'):
            self.assertNotIn(retired, block)
        self.assertNotIn('existingKind: entry?.kind.rawValue', block)
        self.assertNotIn('private func saveEditor()', host)
        adapter = (ROOT / 'ios/App/Sources/SharedEntryDraftAdapter.swift').read_text()
        self.assertIn('EntryDraftCodec().submit(', adapter)
        domain = (ROOT / 'shared-domain/src/commonMain/kotlin/com/fairuniversal/offlineotp/domain/EntryDraftCodec.kt').read_text()
        self.assertIn('finally { old?.destroy() }', domain)
        self.assertIn('clearSshPassword', domain)

    def test_pin_and_counter_submission_use_common_patches_not_native_record_rebuilds(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func submitOtpField()', 1)[1].split('private func submitFileImport()', 1)[0]
        for marker in ['controller.beginOtpField(', 'controller.completeOtpField(', 'controller.otpFieldSurface(',
                       'request.takePin()', 'EntryMutationCodec().setPin(', 'EntryMutationCodec().setCounter(',
                       'store.update(at: Int(request.entryIndex), with: updated)', 'guard completion.accepted']:
            self.assertIn(marker, submit)
        for retired in ['SharedEntryDraftAdapter.create', 'preservingMetadata', 'draft[', 'PIN updated.', 'Counter updated.']:
            self.assertNotIn(retired, submit)
        self.assertIn('openedFields != nil && current?.compact() == openedFields', submit)
        self.assertNotIn('Int32(editorIndex ?? 0)', host)

    def test_confirmed_file_imports_and_direct_browser_action_share_one_submit_path(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func submitFileImport()', 1)[1].split('private func submitPreferences()', 1)[0]
        for marker in ['controller.beginFileImport(', 'controller.completeFileImport(', 'request.takePassword()',
                       'request.archive ? .archive : .individual', 'request.filename', 'guard completion.accepted']:
            self.assertIn(marker, submit)
        self.assertLess(submit.index('guard completion.accepted'), submit.index('pendingImport = Data()'))
        self.assertNotIn('draft[', submit)
        self.assertNotIn('BackupWording.restoreSummary', submit)
        direct = host.split('if command == "passwordImportMode", parts.count > 1 {', 1)[1].split('\n        }', 1)[0]
        self.assertIn('return submitFileImport()', direct)
        self.assertNotIn('store.importBrowserPasswords', direct)
        for method in ['importBrowserPasswords(', 'importFairEmailBackup(', 'importThunderbirdBackup(']:
            self.assertIn('store.' + method, submit)

    def test_preference_submissions_delegate_validation_and_completion_effects_to_kotlin(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func submitPreferences()', 1)[1].split('private func exportSshBossSelection()', 1)[0]
        for marker in ['controller.beginPreferences(', 'controller.completePreferences(', 'guard completion.accepted',
                       'if completion.refreshDisplay', 'if completion.clearImport', 'if completion.offerExport',
                       'PreferencesTransferSubmission.shared.submit(controller: controller, port: port)', 'CardDisplaySubmission.shared.submit(controller: controller, port: port)']:
            self.assertIn(marker, submit)
        self.assertLess(submit.index('guard completion.accepted'), submit.index('onExport(exported, PreferencesTransferSubmission.shared.exportFilename())'))
        for retired in ['draft[', 'No changes were applied', 'settings imported.', 'Choose valid', 'The preferences could not']:
            self.assertNotIn(retired, submit)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        # The hideable notice and the order list are gone from the controller's row set.
        self.assertNotIn('usedTokensNotice', controller)
        self.assertNotIn('sortEntries', controller)
        bridge = read_portable_surface_chain()
        for section, end in [('"prefsExportConfirm" ->', '"prefsConfirm" ->'),
                             ('"cardLayout" ->', '"searchIncludes" ->'),
                             ('"fairEmailExportSelect", "thunderbirdExportSelect" ->', '"searchIncludes" ->')]:
            self.assertIn('busy = dialog.busy', bridge.split(section, 1)[1].split(end, 1)[0])
        # The search-field checklist hands the whole dialog projection to its common renderer,
        # which reads `state.busy` itself rather than the branch naming one field.
        search = bridge.split('"searchIncludes" ->', 1)[1].split('"backupExportDialog" ->', 1)[0]
        self.assertIn('PreferenceChecklistSurfaceContent(dialog, dialogKey,', search)

    def test_backup_export_handoff_only_occurs_after_common_completion_admission(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func confirmSurface()', 1)[1].split('case "backupExportDialog":', 1)[1].split('case "uriImport":', 1)[0]
        for call in ['controller.beginBackupExport(', 'request.takePassword()', 'controller.completeBackupExport(', 'guard completion.accepted', 'onExport(backup.data, backup.name)']:
            self.assertIn(call, submit)
        self.assertLess(submit.index('guard completion.accepted'), submit.index('onExport(backup.data, backup.name)'))
        for retired in ['draft["backupPassword"]', 'draft["backupConfirm"]', 'Enter a backup password first.', 'The backup passwords do not match.']:
            self.assertNotIn(retired, submit)
        self.assertIn('controller.backupExportSurface()', host)
        controller = (ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/PortableVaultController.kt').read_text()
        self.assertIn('private var pending: PortableSubmitRequest? = null', controller)
        self.assertIn('pending?.discard()', controller)
        self.assertIn('if (pending !== request) return false', controller)

    def test_artwork_submission_and_rendered_busy_error_state_are_shared(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func confirmSurface()', 1)[1].split('case "thumbnailEdit":', 1)[1].split('case "thunderbirdConfirm":', 1)[0]
        for call in ['controller.beginArtwork(', 'controller.completeArtwork(', 'store.setThumbnail(at: Int(request.entryIndex), name: request.name)', 'if submission.closeSurface { closeSurface() }']:
            self.assertIn(call, submit)
        for retired in ['draft["thumbnail"]', 'Artwork updated.', 'The artwork could not be saved.']:
            self.assertNotIn(retired, submit)
        bridge = read_portable_surface_chain()
        artwork = bridge.split('"thumbnailEdit" -> {', 1)[1].split('"storageLocation" ->', 1)[0]
        self.assertIn('busy = dialog.busy', artwork)
        self.assertIn('message = dialog.message', artwork)
        picker = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedThumbnailPickerDialog.kt').read_text()
        for marker in ['enabled = !busy', '.clickable(enabled = enabled)', 'message = message.ifEmpty { null }', 'if (busy) ForestText(text = strings.saving)']:
            self.assertIn(marker, picker)

    def test_deletion_submission_is_shared_and_missing_identity_cannot_authorize_removal(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func confirmSurface()', 1)[1].split('case "delete":', 1)[1].split('case "thumbnailEdit":', 1)[0]
        for call in ['controller.beginDelete(', 'controller.completeDelete(', 'store.remove(at: Int(request.entryIndex))', 'openedFields != nil && store.entries[selectedIndex].compact() == openedFields', 'if submission.closeSurface { closeSurface() }']:
            self.assertIn(call, submit)
        for retired in ['Entry removed.', 'The entry could not be removed.', 'The entry changed.']:
            self.assertNotIn(retired, submit)
        self.assertIn('controller.deleteSurface(', host)

    def test_tag_submit_route_and_native_writer_are_removed(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for retired in ('case "tagEdit":', 'controller.beginTags(', 'controller.completeTags(', 'controller.tagsSurface('):
            self.assertNotIn(retired, host)
        store = (ROOT / 'ios/App/Sources/VaultStore.swift').read_text()
        self.assertNotIn('public func setTags(', store)

    def test_biometric_submit_is_shared_and_credential_handoff_is_single_use(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func confirmSurface()', 1)[1].split('case "biometricEnable":', 1)[1].split('case "autoLock":', 1)[0]
        for call in ['controller.beginBiometric(', 'request.takePassword()', 'controller.completeBiometric(', 'guard completion.accepted']:
            self.assertIn(call, submit)
        for retired in ['draft["password"]', 'Quick unlock could not be enabled.', 'Quick unlock enabled.']:
            self.assertNotIn(retired, submit)
        self.assertIn('controller.biometricSurface()', host)

    def test_auto_lock_submit_is_shared_and_host_only_executes_settings_write(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        submit = host.split('private func confirmSurface()', 1)[1].split('case "autoLock":', 1)[1].split('case "passwordChange":', 1)[0]
        for call in ['AutoLockSubmission.shared.submit(controller: controller,', 'SharedAutoLockPort(store: store', 'guard completion.accepted']:
            self.assertIn(call, submit)
        for retired in ['let seconds = Int(raw)', 'Enter a delay', 'Choose a valid', 'previous lock policy', 'Auto-lock settings updated.']:
            self.assertNotIn(retired, submit)
        self.assertIn('controller.autoLockSurface(', host)

    def test_form_change_decisions_are_shared_not_duplicated_in_swift(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        change = host.split('    func change(key:', 1)[1].split('    func action(key:', 1)[0]
        self.assertIn('controller.change(field: key, value: value, active: active, hardwareBusy: hardwareBusy)', change)
        self.assertIn('change.invalidateCredentialWork', change)
        self.assertNotIn('change.replacesSelection', change)
        self.assertNotIn('surfaceKey ==', change)
        self.assertNotIn('value.split', change)
        self.assertNotIn('draft[key] = value', change)
        self.assertIn('get { controller.draftSnapshot() }', host)
        self.assertIn('set { controller.replaceDraft(values: newValue) }', host)
        self.assertNotIn('private var draft: [String: String] =', host)

    def test_apple_navigation_uses_shared_state_and_effect_plan_before_publication(self):
        host = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        # The host resolves the system locale once and assigns every catalogue through it; the
        # `wording` property is that resolver, not the English `VaultHostWording.shared` singleton.
        self.assertIn('private lazy var controller = wording.assignController(to: PortableVaultController())', host)
        self.assertIn('VaultWordingResolver.shared.of(locale: Locale.preferredLanguages.first)', host)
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
        for name in ['cancelMigrationImport', 'clearSshBossImport', 'clearPendingImport']:
            self.assertIn('cleanup.' + name, opening)
            self.assertIn('cleanup.' + name, closing)
        # Hardware cancellation moved into `cancelHardwareSeedCopy()`, which the cleanup plan
        # invokes inside the `cancelHardware` branch before the controller opens the next surface.
        self.assertIn('cancelHardwareSeedCopy()', opening.split('if cleanup.cancelHardware {', 1)[1])
        self.assertLess(opening.index('if cleanup.cancelHardware {'), opening.index('controller.open('))
        self.assertIn('hardwareWriter.cancel()', host.split('private func cancelHardwareSeedCopy() {', 1)[1][:400])
        self.assertLess(closing.index('store.cancelMigrationImport()'), closing.index('controller.close()'))
        self.assertIn('nativeRequestID = UUID()', opening)
        self.assertIn('nativeRequestID = UUID()', closing)
