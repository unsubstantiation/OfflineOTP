"""Source-level coverage guards for the legacy reports summarized in issue #39.

These assertions complement executable JVM and instrumentation tests; they do not replace vendor,
TalkBack, cloud-provider, or third-party OpenPGP application testing.
"""
from pathlib import Path
import unittest
from host_sources import read_main_activity

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/com/fairuniversal/offlineotp"
UI_FOUNDATION = ROOT / "ui-foundation/src/commonMain/kotlin/com/fairuniversal/offlineotp"
CORE = ROOT / "jvm-adapters/src/main/kotlin/com/fairuniversal/offlineotp"
TEST = ROOT / "app/src/test/kotlin/com/fairuniversal/offlineotp"
JVM_ADAPTERS_TEST = ROOT / "jvm-adapters/src/test/kotlin/com/fairuniversal/offlineotp"
ANDROID_TEST = ROOT / "app/src/androidTest/kotlin/com/fairuniversal/offlineotp"


def read(path: Path) -> str:
    return path.read_text(encoding="utf-8")


class Issue39RegressionCoverageTest(unittest.TestCase):
    def test_authentication_cancellation_stays_fail_closed(self):
        main = read_main_activity()
        policy = read(JVM_ADAPTERS_TEST / "Utilities/AuthenticationResultPolicyTest.kt")
        self.assertIn("AuthenticationResultPolicy.accepts", main)
        self.assertIn("VaultSession.lock(SessionLockReason.AUTHENTICATION)", main)
        self.assertIn("finishAndRemoveTask()", main)
        self.assertIn("canceledAuthenticationCannotUnlock", policy)
        self.assertIn("unrelatedOrStaleResultsCannotUnlock", policy)

    def test_stale_card_callbacks_guard_indexes_before_access(self):
        adapter = read(APP / "View/AndroidVaultController.kt")
        guards = read(JVM_ADAPTERS_TEST / "View/EntryIndexGuardTest.kt")
        hide = adapter[adapter.index("private fun hideEntry("):adapter.index("private fun showActionDialog(")]
        self.assertLess(hide.index("EntryIndexGuard.isValid"), hide.index("entries.getEntry(realIndex)"))
        update = adapter[adapter.index("private fun updateLastUsedAndFrequency("):adapter.index("/** Swaps two entries")]
        self.assertLess(update.index("EntryIndexGuard.isValid"), update.index("ownedEntries[realIndex]"))
        self.assertIn("acceptsOnlyIndexesInsideTheCurrentList", guards)

    def test_shared_bars_carry_the_accessibility_labels_that_replaced_the_speed_dial(self):
        main = read_main_activity()
        # The speed dial and its TalkBack scope handling went with the hidden main shell; the shared
        # bars own the labels, so they must describe add/tools/lock for screen readers.
        self.assertNotIn("SpeedDial", main)
        self.assertNotIn("IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS", main)
        bars = read(UI_FOUNDATION / "ui/vault/SharedVaultToolsDialog.kt")
        self.assertIn("fun SharedVaultToolsBar(", bars)
        for label in ("addContentDescription", "toolsContentDescription"):
            self.assertIn(label + ": String? = null", bars, label)
        screen = read(UI_FOUNDATION / "ui/vault/PortableVaultScreen.kt")
        self.assertIn("addEntryDescription", screen)
        self.assertIn("toolsDescription", screen)
        # The card button descriptions the device renderer spelled itself live in the shared card
        # catalogue now; P6 deleted the renderer, so the labels are pinned where they are read.
        card = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/"
                    "PortableCardStrings.kt")
        self.assertIn("val commandDescription:", card)
        self.assertIn("val revealDescription:", card)
        device_test = read(ANDROID_TEST / "MainActivityAccessibilityDeviceTest.kt")
        self.assertIn("sharedVaultFrameExposesOneAccessibleScreen", device_test)
        self.assertIn("TalkBack traversal itself still", device_test)

    def test_encrypted_backup_has_host_crypto_and_fake_saf_round_trips(self):
        crypto = read(TEST / "Utilities/EncryptionHelperTest.kt")
        sandbox = read(ROOT / "scripts/kotlin-sandbox/Checks.kt")
        self.assertIn("aesGcmUsesTheNistVector", crypto)
        self.assertIn("encryptedBackupFrameRoundTripsCurrentFormat", crypto)
        self.assertIn("encrypted backups round-trip through the SAF writer", sandbox)
        self.assertIn("wrong passwords/tampering", sandbox)

    def test_backup_location_uses_persisted_content_tree_and_provider_failures_are_handled(self):
        settings = read(APP / "Activities/SettingsActivity.kt")
        backup = read(APP / "Activities/BackupActivity.kt")
        helper = read(APP / "Utilities/BackupHelper.kt")
        self.assertIn("Intent.ACTION_OPEN_DOCUMENT_TREE", settings)
        self.assertIn("takePersistableUriPermission", settings)
        self.assertIn('"content" == treeUri.getScheme()', settings)
        self.assertIn("DocumentFile.fromTreeUri", helper)
        self.assertIn("createFile(backupMimeType(type)", helper)
        self.assertIn("catch (error: ActivityNotFoundException)", settings)
        self.assertIn("catch (error: ActivityNotFoundException)", backup)
        self.assertIn("catch (error: SecurityException)", backup)
        sandbox = read(ROOT / "scripts/kotlin-sandbox/Checks.kt")
        self.assertIn("encrypted backups round-trip through the SAF writer", sandbox)
        self.assertIn("automatic backups create unique documents under a selected SAF tree", sandbox)

    def test_relock_timeout_is_deadline_based_and_covers_pause(self):
        timer = read(CORE / "Utilities/ScreenTimerController.kt")
        tests = read(JVM_ADAPTERS_TEST / "Utilities/ScreenTimerControllerTest.kt")
        main = read_main_activity()
        self.assertIn("suspendForeground", timer)
        self.assertIn("inactivityRelockExpired", main)
        self.assertIn("backgroundTimeCountsTowardsTheInactivityDeadline", tests)
        self.assertIn("elapsedRealtime", timer)
        self.assertIn("pause", tests)

    def test_backup_picker_result_is_deferred_until_vault_is_unlocked(self):
        main = read_main_activity()
        backup = read(APP / "Activities/BackupActivity.kt")
        self.assertIn("pendingBackupActionCode = actionCode", main)
        self.assertIn('uri.getScheme() != "content"', main)
        self.assertIn("VaultSession.getKey() == null) return", main)
        self.assertIn("pendingResumeRequestCode", backup)
        self.assertIn("forwardDeferredAction(activeCode, activeUri, activeActionReplace)", backup)
        self.assertIn("tryResumePendingPickerAction()", backup)

    def test_keystore_alias_loss_is_instrumented_without_regeneration(self):
        device_test = read(ANDROID_TEST / "ApplicationTest.kt")
        helper = read(APP / "Utilities/KeyStoreHelper.kt")
        self.assertIn("androidKeyStoreWrappingKeyCanBeLoadedAndMissingAliasesFailClosed", device_test)
        self.assertIn("loadAsymmetricKeyPair(context, alias)", device_test)
        self.assertIn("if (store.containsAlias(alias)) store.deleteEntry(alias)", device_test)
        self.assertIn("fun loadAsymmetricKeyPair", helper)

    def test_reported_qr_image_is_decoded_with_real_device_libraries(self):
        device_test = read(ANDROID_TEST / "QrCodeImportDeviceTest.kt")
        self.assertIn("otpauth://totp/CCP:123456?secret=3KJPWL4V4MSKDPD6", device_test)
        self.assertIn("QRCodeWriter()", device_test)
        self.assertIn("ScanQRCodeFromFile.scanQRImage", device_test)
        self.assertIn("malformedImageIsRejectedWithoutCrashing", device_test)

    def test_intro_orientation_and_settings_tap_have_device_regressions(self):
        intro_test = read(ANDROID_TEST / "IntroScreenLaunchTest.kt")
        settings_test = read(ANDROID_TEST / "ActivityReachabilityDeviceTest.kt")
        self.assertIn("introScreenDoesNotForceAnOrientation", intro_test)
        self.assertIn("ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED", intro_test)
        self.assertIn("choice.confirmSelection(0)", settings_test)
        self.assertIn("SingleChoiceSelectionComposeView", settings_test)
        self.assertIn("changing the Settings option finished the screen", settings_test)

    def test_entry_tap_policy_and_plaintext_restore_failures_are_covered(self):
        # The delayed single/double disambiguation is the shared renderer's combinedClickable
        # wiring plus Compose's own window; the app-level policy is the shared tap-mode dispatch,
        # covered by the shared presenter suite (the retired TapSequenceController state machine
        # was a View-era duplicate of both).
        renderer = read(UI_FOUNDATION / "ui/vault/SharedVaultRenderer.kt")
        self.assertIn("onClick = content.onTap?.let", renderer)
        self.assertIn("onDoubleClick = content.onDoubleTap?.let", renderer)
        presenter_test = read(ROOT / "ui-model/src/desktopTest/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultPresenterTest.kt")
        self.assertIn("fun setCompleteDisplaySettingsWiresLabelSizeExpiringHighlightAndTapModes()", presenter_test)
        self.assertIn("actions.onCardTap?.invoke(card)", presenter_test)
        self.assertIn("actions.onCardDoubleTap?.invoke(card)", presenter_test)
        backup = read(APP / "Activities/BackupActivity.kt")
        self.assertNotIn("PlainTextBackupDecoder", (APP / "Tasks/PlainTextRestoreTask.kt").read_text() if (APP / "Tasks/PlainTextRestoreTask.kt").exists() else "")
        self.assertNotIn("PlainTextBackupDecoder", (CORE / "Utilities/PlainTextBackupDecoder.kt").read_text() if (CORE / "Utilities/PlainTextBackupDecoder.kt").exists() else "")
        self.assertIn("BackupTaskPresentation.complete(taskKind(result.resultType), result.success, result.payload != null)", backup)
        self.assertIn("BackupTaskRoute.RESTORE_PREVIEW -> previewRestore(requireNotNull(result.payload), true)", backup)
        policy = read(ROOT / "ui-contract/src/commonMain/kotlin/com/fairuniversal/offlineotp/ui/portable/BackupTaskPresentation.kt")
        self.assertIn("success && hasDecodedPayload", policy)
        self.assertNotIn("result.payload!!", backup)
        task_host = read(APP / "Activities/BackgroundTaskActivity.kt")
        outcome = task_host[task_host.index("private fun handleTaskOutcome"):task_host.index("private fun checkBackgroundTask")]
        self.assertLess(outcome.index("setupUiForTaskState(false)"), outcome.index("onTaskResult"),
                        "restore progress must stop before the failure result is displayed")


    def test_back_key_and_inactivity_relock_have_device_regressions(self):
        flow = read(ANDROID_TEST / "AuthenticationFlowDeviceTest.kt")
        # #208: a cancelled prompt must fail closed; the positive case must still unlock.
        self.assertIn("aCancelledUnlockPromptCannotRevealTheVault", flow)
        self.assertIn("prompt!!.onBackPressed()", flow)
        self.assertIn("awaitFinishing(main)", flow)
        # MainActivity leaves RESUMED while the prompt is up, so the test must not require it.
        self.assertIn("DeviceTestSupport.startActivity(context, MainActivity::class.java)", flow)
        self.assertIn("theConfiguredPasswordStillUnlocksTheVault", flow)
        # A vault an older release set up with the removed PIN login must still open: the stored
        # method reads as a password instead of throwing or skipping the prompt.
        self.assertIn("aVaultStoredAsAPinStillOpensThroughThePasswordPrompt", flow)
        # #712: background time must count towards the elapsed-realtime deadline.
        self.assertIn("backgroundTimeCountsTowardsTheInactivityRelock", flow)
        self.assertIn("INACTIVITY_SECONDS * 1_000L + 700L", flow)
        # The expired deadline revokes the session in onResume and goes straight to the prompt.
        self.assertIn("background time did not trigger the inactivity prompt", flow)
        self.assertIn("the idle-expired session still held a vault key", flow)
        self.assertIn("the entry list came back after the inactivity timeout", flow)

    def test_obscured_touch_rejection_has_a_device_regression(self):
        device_test = read(ANDROID_TEST / "ObscuredTouchDeviceTest.kt")
        base = read(APP / "Activities/BaseActivity.kt")
        self.assertIn("MotionEvent.FLAG_WINDOW_IS_OBSCURED", base)
        self.assertIn("MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED", base)
        self.assertIn("aFullyObscuredTapIsRejected", device_test)
        self.assertIn("aPartiallyObscuredTapIsRejected", device_test)
        self.assertIn("aNormalTapIsDeliveredAndClicks", device_test)
        self.assertIn("InputDevice.SOURCE_TOUCHSCREEN", device_test)
        # View.onTouchEvent posts its click runnable, so the test drains the queue before asserting.
        self.assertIn("waitForIdleSync()", device_test)
        # The flag-word overload is the only public way to build an obscured MotionEvent.
        self.assertIn("MotionEvent.obtain(now, now, action, 1, properties, coordinates", device_test)

    def test_encrypted_and_plaintext_restore_have_device_regressions(self):
        restore = read(ANDROID_TEST / "BackupRestoreDeviceTest.kt")
        for needle in (
            "currentEncryptedBackupIsRestored",
            "aHeaderlessPre063EncryptedBackupIsRejected",
            "aWrongPasswordIsRejected",
            "aTruncatedEncryptedBackupIsRejected",
            "aMissingDocumentFailsWithoutCrashing",
        ):
            self.assertIn(needle, restore)
        for gone in ("aLegacyPlaintextBackupIsRestored", "malformedPlaintextIsRejected", "PlainTextRestoreTask", "backup_toast_plaintext_invalid"):
            self.assertNotIn(gone, restore)
        self.assertIn("EncryptedRestoreTask(", restore)
        self.assertIn("backup_toast_import_decryption_failed", restore)

    def test_screen_off_lock_has_a_device_regression(self):
        device_test = read(ANDROID_TEST / "ScreenOffLockDeviceTest.kt")
        base = read(APP / "Activities/BaseActivity.kt")
        self.assertIn("Intent.ACTION_SCREEN_OFF", base)
        self.assertIn("VaultSession.lock(SessionLockReason.SCREEN_OFF)", base)
        self.assertIn("screenOffRevokesTheSessionAndClosesTheScreen", device_test)
        self.assertIn("activity.ScreenOffReceiver().onReceive(", device_test)
        self.assertIn("assertNull(\"screen-off did not revoke the vault key\"", device_test)
        self.assertIn("screen-off left the decrypted entries on display", device_test)
        # MainActivity stays alive on screen-off so the return trip lands on the unlock prompt.
        self.assertIn("shouldDestroyOnScreenOff", base)
        self.assertIn("MainActivity should stay alive", device_test)

    def test_screen_off_teardown_policy_is_shared_with_a_host_test(self):
        policy = read(CORE / "Utilities/BackupScreenOffPolicy.kt")
        backup = read(APP / "Activities/BackupActivity.kt")
        host_test = read(JVM_ADAPTERS_TEST / "Utilities/BackupScreenOffPolicyTest.kt")
        self.assertIn("BackupScreenOffPolicy.shouldFinish(", backup)
        self.assertIn("pickerPending", policy)
        self.assertIn("everyPendingOperationBlocksTeardown", host_test)
        self.assertIn("aRunningTaskKeepsTheScreenAliveEvenWhenNothingElseIsPending", host_test)


if __name__ == "__main__":
    unittest.main()
