"""Structural ownership checks only; native execution remains a separate, required lane."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
PORTABLE = ROOT / 'ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable'


class NativePresentationFollowupOwnershipTest(unittest.TestCase):
    def test_hardware_capability_summary_is_formatted_in_common_code(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('summary.showTransportAvailability = true', swift)
        self.assertNotIn('private var hardwareTransportStatus', swift)
        self.assertNotIn('Connected-key protocol support is checked separately.', swift)
        summary = (PORTABLE / 'PortableHardwareSummary.kt').read_text()
        self.assertIn('words.transportAvailability(supportedNfc, supportedUsb)', summary)
        surfaces = (PORTABLE / 'VaultHardwareSurfaces.kt').read_text()
        self.assertEqual(3, surfaces.count('summary.status(text)'))

    def test_swift_cycles_are_delegated_with_authority_and_session(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        branch = swift.split('case "type", "emailCycleProto", "emailCycleInEnc", "emailCycleOutEnc":', 1)[1].split('case "toggleEmailSecrets":', 1)[0]
        self.assertIn('controller.cycleEditorOption(action: command, fallbackKind: editorKind.rawValue,', branch)
        self.assertIn('sessionGeneration: Int64(store.generation)', branch)
        self.assertIn('authorized: active && foreground && store.isUnlocked', branch)
        self.assertNotIn('draft[', branch)
        common = (PORTABLE / 'PortableVaultController.kt').read_text()
        cycle = common.split('fun cycleEditorOption(', 1)[1].split('fun change(field:', 1)[0]
        for guard in ('submitting || !authorized || navigation.generation != sessionGeneration',
                      'navigation.key != VaultSurfaceKeys.EDITOR', 'navigation.key != VaultSurfaceKeys.EMAIL_EDITOR',
                      'EntryDraftCodec().offerableKinds()'):
            self.assertIn(guard, cycle)

    def test_common_hardware_completion_decides_code_publication(self):
        common = (PORTABLE / 'HardwareOathCommandFlow.kt').read_text()
        self.assertIn('val succeeded = outcome == HardwareOperationOutcome.SUCCESS && nativeError == null', common)
        self.assertIn('message, !mutation && succeeded)', common)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        branch = swift.split('private func runHardware(', 1)[1].split('private func close()', 1)[0]
        self.assertIn('guard completion.accepted else {', branch)
        self.assertIn('if completion.clearAccounts {', branch)
        self.assertIn('self.hardwareCode = completion.publishCode ? result.code : nil', branch)
        self.assertIn('self.hardwareCodeExpiry = completion.publishCode ? result.expires : nil', branch)

    def test_quick_preference_effects_apply_common_plan_and_feedback(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        branch = swift.split('case "hideIssuer", "backupTimestamp":', 1)[1].split('case "passwordImportPreview":', 1)[0]
        self.assertIn('PreferenceTogglePresentation.shared.plan(', branch)
        self.assertIn('store.setHideIssuer(plan.nextValue)', branch)
        self.assertIn('store.setBackupAppendDateTime(plan.nextValue)', branch)
        self.assertIn('plan.completion(saved: saved, words:', branch)
        self.assertNotIn('filenames will', branch)
        self.assertNotIn('Issuer titles', branch)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        hide = desktop.split('}, toggleHideIssuer = {', 1)[1].split('}, configureSearchFields = {', 1)[0]
        stamp = desktop.split('}, toggleBackupTimestamp = {', 1)[1].split('}, automaticBackup = {', 1)[0]
        for block, setter in ((hide, 'controller.trySaveHideIssuer(plan.nextValue)'),
                              (stamp, 'controller.trySaveBackupAppendDateTime(plan.nextValue)')):
            self.assertIn('PreferenceTogglePresentation.plan(', block)
            self.assertIn(setter, block)
            self.assertIn('plan.completion(saved, VaultSentences.preferences)', block)
            self.assertIn('lifetime.checkActive() && !vault.isLocked', block)
        self.assertIn('if (saved) presenter.setHideIssuer(plan.nextValue)', hide)

    def test_sshboss_candidate_names_and_key_presence_do_not_depend_on_native_formatting(self):
        common = (PORTABLE / 'SshBossCandidatePresentation.kt').read_text()
        self.assertIn('AccountName.of(issuer, account,', common)
        projection = (PORTABLE / 'VaultSshBossSurfaces.kt').read_text()
        self.assertIn('SshBossCandidatePresentation.label(candidate.kind, "", candidate.label, strings)', projection)
        renderer = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedPortableSurface.kt').read_text()
        self.assertNotIn('rowDetail("sshBossKey") == "Key selected"', renderer)
        for name in ('app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt',
                     'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt'):
            self.assertIn('SshBossCandidatePresentation.label(', (ROOT / name).read_text())
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('SshBossCandidatePresentation.shared.name(issuer:', swift)

    def test_sshboss_form_and_direct_native_callbacks_share_validation(self):
        policy = (PORTABLE / 'SshBossExportInput.kt').read_text()
        for marker in ('selected.isEmpty()', 'it == null || it !in eligible',
                       'selected.distinct().size != selected.size', 'if (plainText) return null',
                       'EncryptedExportInput.validationError('):
            self.assertIn(marker, policy)
        form = (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SshBossExportDialog.kt').read_text()
        self.assertEqual(2, form.count('SshBossExportInput.validationError('))
        common = (PORTABLE / 'PortableVaultController.kt').read_text()
        submit = common.split('fun beginSshBossExport(', 1)[1].split('fun completeSshBossExport(', 1)[0]
        self.assertIn('SshBossExportInput.validationError(indices, eligible, plain, password, confirmation, strings)', submit)
        self.assertIn('snapshot.revision != currentRevision', submit)
        self.assertIn('draft = draft - setOf("sshBossExportPassword", "sshBossExportConfirm")', submit)
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityImportExport.kt').read_text()
        submit = android.split('internal fun MainActivity.chooseSshBossExport()', 1)[1].split('internal fun MainActivity.prepareSshBossExport(', 1)[0]
        self.assertIn('SshBossExportInput.validationError(', submit)
        self.assertIn('selected.toList(), entries.indices.toSet(), plainText, password, confirmation', submit)
        desktop = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        submit = desktop.split('val sshBossExportRequest = sshBossExporter.pending', 1)[1].split('if (sshBossExporter.saved)', 1)[0]
        self.assertLess(submit.index('SshBossExportInput.validationError('), submit.index('candidates[it].first'))
        self.assertIn('sshBossExporter.pending === sshBossExportRequest', submit)

    def test_no_host_offers_an_order_list_or_a_usage_notice(self):
        # The sort menu and the token-usage notice it could raise were deleted outright, so no
        # client may keep a chip row, an order index the host parses, or a remembered answer for a
        # notice: reordering is a row move now, and its one implementation is the shared list.
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityVaultView.kt').read_text()
        projection = (ROOT / 'jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultProjection.kt').read_text()
        surfaces = (PORTABLE / 'VaultPreferenceSurfaces.kt').read_text()
        for text in (swift, android, projection, surfaces):
            for retired in ('SortPresentation', 'sortOptions', 'sortIndex', 'sortLabel',
                            'tokenUsageNotice', 'usedTokensNotice'):
                self.assertNotIn(retired, text)
        self.assertNotIn('SortPresentation.kt', ' '.join(
            p.name for p in (PORTABLE.parent).glob('*.kt')))
        # The shared list is the one place a row is drawn with its arrows.
        list_renderer = ((ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultRenderer.kt').read_text()
                         + (ROOT / 'ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/vault/SharedVaultComponents.kt').read_text())
        self.assertIn('fun SharedVaultReorderColumn(', list_renderer)
        self.assertIn('reorder: SharedReorderStrings? = null', list_renderer)

    def test_plain_route_and_picker_mapping_are_common_and_applied_in_order(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        action = swift.split('private func surfaceAction(', 1)[1]
        route = action.split('if let route = PortableActionNavigation.shared.route(', 1)[1].split('if ExportSelectionPresentation.shared.handles(', 1)[0]
        self.assertIn('surfaceGeneration: surfaceNavigation.generation, sessionGeneration: Int64(store.generation)', route)
        order = ['if route.cancelPayload', 'if route.closeCurrent', 'if route.clearDraft',
                 'if let surface = route.surface', 'if let picker = route.picker']
        offsets = [route.index(marker) for marker in order]
        self.assertEqual(sorted(offsets), offsets)
        for retired in ('case "prefsExport":', 'case "switchToUriImport":', 'case "qrImageFromTools":',
                        'case "backupImport", "csvImport", "importPasswordsCsv", "prefsImport",'):
            self.assertNotIn(retired, action)
        common = (PORTABLE / 'PortableActionNavigation.kt').read_text()
        for marker in ('"prefsImport" -> PortableActionRoute(picker = "preferences", closeCurrent = true)',
                       '"qrImageFromTools" -> PortableActionRoute(surface = VaultSurfaceKeys.URI_IMPORT, picker = "qrImage", cancelPayload = true)',
                       'authorized && !submitting && (currentSurface.isEmpty() || surfaceGeneration == sessionGeneration)'):
            self.assertIn(marker, common)

    def test_export_selection_does_not_fall_through_to_unconfirmed_native_csv(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('ExportSelectionPresentation.shared.plan(action: command,', swift)
        self.assertIn('guard selection.accepted, let surface = selection.surface else', swift)
        self.assertIn('if selection.requiresSshBossSnapshot', swift)
        common = (PORTABLE / 'ExportSelectionPresentation.kt').read_text()
        for key in ('PASSWORD_EXPORT', 'ARCHIVE_EXPORT', 'SSHBOSS_EXPORT'):
            self.assertIn('VaultSurfaceKeys.' + key, common)
        self.assertIn('PortableActionNavigation.admitted(', common)

    def test_mode_switches_reuse_creation_defaults_instead_of_native_form_decisions(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        # Adding opens the creation form for non-OTP categories; OTP categories open the QR-tool
        # menu, and the otpauth:// importer is a tools-menu row on the iPhone, so a mode switch
        # still cannot reach it.
        self.assertNotIn('qrImportForAdd', swift)
        self.assertNotIn('surfaceAction("uriImport")', swift)
        self.assertIn('openCreator(EntryEditorRouting.shared.creation(category: category))', swift)
        self.assertIn('if let creation = EntryEditorRouting.shared.creationAction(action: command)', swift)
        self.assertIn('openCreator(creation)', swift)
        self.assertNotIn('case "switchToManualEditor":', swift)
        self.assertIn('PortableActionNavigation.shared.admitted(currentSurface: surfaceKey,', swift)
        common = (PORTABLE / 'EntryEditorRouting.kt').read_text()
        for route in ('"switchToManualEditor" -> creation("OTP")',
                      '"switchToPasswordEditor" -> creation("PASSWORDS")',
                      '"switchToEmailEditor" -> creation("EMAILS")'):
            self.assertIn(route, common)

    def test_all_hosts_share_card_copy_choice_and_only_extract_native_values(self):
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        branch = android.split('private fun copyHandler(', 1)[1].split('/** Persist usage', 1)[0]
        self.assertIn('CredentialCopyPresentation.route(selected.getType().name,', branch)
        self.assertIn('CredentialCopyRoute.USERNAME -> username', branch)
        self.assertLess(branch.index('recordCopyUse(selected)'), branch.index('copyWithFeedback(otp)'))
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryCopy.kt').read_text()
        self.assertIn('CredentialCopyPresentation.route(target.getType().name,', desktop)
        self.assertIn('immediate = route.immediate', desktop)
        compose = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('request.immediate && request.fields.size == 1', compose)
        self.assertNotIn('request.fields.size == 1 && card.kind != VaultEntryKind.SSH_KEYS', compose)
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        branch = swift.split('private func copyCredential(', 1)[1].split('private func copyAccount(', 1)[0]
        self.assertIn('CredentialCopyPresentation.shared.route(kind:', branch)
        self.assertIn('case .username: copySecret(username, label: words.userName, at: index)', branch)
        self.assertNotIn('Set(choices.map', swift)
        self.assertEqual(2, swift.count('EntryCopyPresentation.shared.confirmation('))
        self.assertNotIn('the clipboard clears in', swift)

    def test_entry_modal_choices_and_child_navigation_are_common(self):
        swift = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        self.assertIn('EntryModalPresentation.shared.plan(action: action,', swift)
        self.assertIn('EntryModalPresentation.shared.handles(action: command)', swift)
        self.assertIn('return openEditorChild(child, index: index)', swift)
        self.assertIn('_ = openEntryModal(action: action, index: position)', swift)
        self.assertIn('displayedEntries[position] == store.entries[position]', swift)
        modal = swift.split('private func openEntryModal(', 1)[1].split('// MARK: - Shared dialog callbacks', 1)[0]
        self.assertIn('revealed: store.isRevealed(entry)', modal)
        self.assertIn('surfaceGeneration: surfaceNavigation.generation, sessionGeneration: Int64(store.generation)', modal)
        self.assertNotIn('entry.kind == .hotp', modal)
        self.assertNotIn('entry.kind == .motp', modal)
        android = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/View/AndroidVaultController.kt').read_text()
        for action in ('pin', 'counter'):
            self.assertIn('if (!permitsEntryModal("' + action + '", entry)) return@BiConsumer', android)
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt').read_text()
        self.assertIn('EntryModalPresentation.plan(action,', desktop)
        for action in ('qr', 'counter', 'details'):
            self.assertIn('permitsModal("' + action + '", entry,', desktop)

    def test_desktop_copy_feedback_and_minimize_policy_are_common(self):
        compose = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        body = compose.split('fun reportCopyOutcome(', 1)[1].split('fun performCopy(', 1)[0]
        self.assertIn('EntryCopyPresentation.complete(result,', body)
        self.assertIn('copyNotice = completion.message', body)
        self.assertIn('if (completion.minimize && window is java.awt.Frame)', body)
        self.assertNotIn('when (result)', body)
        self.assertNotIn('No copyable', compose)
        self.assertNotIn('Timestamp backup filenames: On', compose)
        shared = (PORTABLE / 'EntryCopyPresentation.kt').read_text()
        self.assertIn('minimizeOnCopy && outcome == EntryCopyOutcome.COPIED', shared)
        desktop = (ROOT / 'desktop/src/main/kotlin/com/fairuniversal/offlineotp/desktop/control/DesktopEntryActions.kt').read_text()
        self.assertIn('EntryModalPresentation.title(surface,', desktop)
        self.assertNotIn('title = "QR code', desktop)
        self.assertNotIn('title = "Password details', desktop)

    def test_desktop_picker_results_use_shared_epoch_and_request_admission(self):
        compose = (ROOT / 'desktop-compose/src/main/kotlin/com/fairuniversal/offlineotp/desktop/compose/ComposeMain.kt').read_text()
        self.assertIn('val pickerFlow = remember(vault, lifetime) { FilePickerFlow(', compose)
        self.assertIn('override fun generation() = vault.generation', compose)
        self.assertIn('pickerFlow.select(purpose, choose, selected, { copyNotice = it }, eligible = current)', compose)
        self.assertIn('onDispose { pickerFlow.close() }', compose)
        self.assertIn('restorePicker.select(FilePickerPurpose.OPEN_ENCRYPTED_BACKUP,', compose)
        # OPEN_SSHBOSS_KEY left the host when SSHBoss key-file selection was retired: the shared
        # import surface gets `allowKeyFileSelection = false` and the picker purpose is only a
        # DesktopSavePicker request now.
        for purpose in ('EXPORT_ENCRYPTED_BACKUP', 'EXPORT_SSHBOSS', 'OPEN_ENCRYPTED_BACKUP',
                        'OPEN_PASSWORDS', 'OPEN_EMAIL', 'OPEN_THUNDERBIRD', 'OPEN_SSHBOSS',
                        'OPEN_PREFERENCES', 'OPEN_QR_IMAGE', 'EXPORT_ARCHIVE',
                        'EXPORT_PASSWORDS', 'EXPORT_EMAIL', 'EXPORT_THUNDERBIRD', 'EXPORT_PREFERENCES'):
            self.assertIn('selectFile(FilePickerPurpose.' + purpose + ',', compose)
        self.assertNotIn('could not be selected.', compose)
        for owner in ('archiveExporter', 'passwordExporter', 'emailExporter', 'thunderbirdExporter'):
            self.assertIn('{ ' + owner + '.pending === ', compose)
        common = (PORTABLE / 'FilePickerFlow.kt').read_text()
        self.assertIn('closed || selecting', common)
        self.assertIn('port.generation() == epoch', common)
        self.assertIn('current(epoch) && eligible() && current(epoch)', common)
        self.assertIn('if (!live()) { discard(value); return false }', common)
        self.assertLess(common.index('if (!live()) { discard(value); return false }'), common.index('try { selected(value) }'))
        self.assertIn('failed(words.selectionFailed)', common)


if __name__ == '__main__':
    unittest.main()
