package com.fairuniversal.offlineotp

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.fairuniversal.offlineotp.ui.host.vaultComposeView
import com.fairuniversal.offlineotp.ui.vault.VaultActions
import com.fairuniversal.offlineotp.ui.vault.VaultAppearance
import com.fairuniversal.offlineotp.ui.vault.VaultCardState
import com.fairuniversal.offlineotp.ui.vault.VaultViewHost
import com.fairuniversal.offlineotp.ui.vault.VaultEntryKind
import com.fairuniversal.offlineotp.ui.vault.VaultStrings
import com.fairuniversal.offlineotp.ui.vault.VaultUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real Compose semantics/lifecycle tests. The sandbox only type-checks these; it cannot run them. */
@RunWith(AndroidJUnit4::class)
class ComposeVaultDeviceTest {
    @Test fun passwordUnlockOffersExplicitBiometricOptInAndDisablesItWhileBusy() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(
                compose.activity, "Unlock fixture", "", "Unlock", "Working", "Hardware", "Biometric",
                "Password", "Show", "Hide", false, false, {}, {},
                enrollmentLabel = "Enable Biometric Unlock", canEnroll = true)
            page.render(false, false, false, true)
            compose.activity.setContentView(page)
            assertEquals(false, page.enableBiometrics)
        }
        compose.onNodeWithText("Enable Biometric Unlock").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(true, page.enableBiometrics)
            page.render(true, false, false, true)
        }
        compose.onNodeWithText("Enable Biometric Unlock").assertIsNotEnabled()
    }

    @Test fun setupPasswordOffersBiometricOptInWithoutStartingEnrollmentOnTap() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView
        var created = 0
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView(
                compose.activity, com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings(),
                com.fairuniversal.offlineotp.ui.unlock.SharedSetupStrings(), { _, _ -> null }, {}, { created++ }, {},
                enrollmentLabel = "Enable Biometric Unlock", canEnroll = true)
            compose.activity.setContentView(page)
            assertEquals(false, page.enableBiometrics)
        }
        compose.onNodeWithText("Enable Biometric Unlock").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(true, page.enableBiometrics)
            assertEquals(0, created)
            page.render(true, false)
        }
        compose.onNodeWithText("Enable Biometric Unlock").assertIsNotEnabled()
    }

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val strings = VaultStrings.English
    private val card = VaultCardState(
        id = 1L, kind = VaultEntryKind.OTP, issuer = "Example", label = "alice",
        thumbnailName = "GitHub", token = "123 456", previousToken = "654 321",
        detailsVisible = true, revealed = true, copyable = true, customPeriodSeconds = 45
    )

    private fun frame(row: VaultCardState) = VaultUiState(cards = listOf(row), totalEntries = 1)

    @Test
    fun frameReplacementUsesCurrentActionsAndClearIsTerminal() {
        lateinit var view: VaultViewHost
        var firstCopies = 0
        var secondCopies = 0
        compose.runOnIdle {
            val localized = strings.copy(customPeriod = { seconds ->
                compose.activity.getString(R.string.format_custom_period, seconds)
            })
            view = VaultViewHost(localized, VaultActions(), VaultAppearance(showControls = false))
            compose.activity.setContentView(vaultComposeView(compose.activity, view))
            view.render(frame(card), VaultActions(onCopyToken = { firstCopies++ }))
        }
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(compose.activity.getString(R.string.format_custom_period, 45),
            useUnmergedTree = true).assertExists()
        compose.onNodeWithText(strings.copyAction, useUnmergedTree = true).performClick()
        compose.runOnIdle {
            assertEquals(1, firstCopies)
            view.render(frame(card.copy(token = "222 333")), VaultActions(onCopyToken = { secondCopies++ }))
        }
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("222 333", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(strings.copyAction, useUnmergedTree = true).performClick()
        compose.runOnIdle {
            assertEquals(1, firstCopies)
            assertEquals(1, secondCopies)
            view.clear()
            view.render(frame(card), VaultActions(onCopyToken = { secondCopies++ }))
        }
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("222 333", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText(strings.copyAction, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun disablingThumbnailsSkipsTheHostArtworkLoader() {
        lateinit var view: VaultViewHost
        var requests = 0
        compose.runOnIdle {
            view = VaultViewHost(strings, VaultActions(),
                VaultAppearance(showControls = false, showThumbnails = false),
                artworkLoader = { requests++; null })
            compose.activity.setContentView(vaultComposeView(compose.activity, view))
            view.render(frame(card))
        }
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertExists()
        compose.runOnIdle {
            assertEquals(0, requests)
            view.clear()
        }
    }

    @Test
    fun concealedFramesHaveNoProtectedTextOrArtworkRequests() {
        lateinit var view: VaultViewHost
        val requests = ArrayList<String>()
        // Mirrors the controller's redacted frame, not an entry with secrets merely hidden by styling.
        val concealed = card.copy(detailsVisible = false, revealed = false, copyable = false,
            token = null, previousToken = null, thumbnailName = "", customPeriodSeconds = null)
        compose.runOnIdle {
            view = VaultViewHost(strings, VaultActions(), VaultAppearance(showControls = false),
                artworkLoader = { name ->
                    requests.add(name)
                    Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).asImageBitmap()
                })
            compose.activity.setContentView(vaultComposeView(compose.activity, view))
            view.render(frame(concealed))
        }
        compose.onNodeWithText("alice", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("45 s", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(emptyList<String>(), requests)
            view.render(frame(card))
        }
        compose.onNodeWithText("123 456", useUnmergedTree = true).assertExists()
        compose.runOnIdle {
            assertEquals(listOf("GitHub"), requests)
            view.render(frame(card.copy(token = "222 333")))
        }
        compose.onNodeWithText("222 333", useUnmergedTree = true).assertExists()
        compose.runOnIdle {
            assertEquals(listOf("GitHub"), requests) // A tick must not reload artwork.
            view.render(frame(card.copy(thumbnailName = "Google")))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(listOf("GitHub", "Google"), requests)
            view.render(frame(concealed))
        }
        for (text in listOf("123 456", "654 321", "45 s", strings.copyAction)) {
            compose.onNodeWithText(text, useUnmergedTree = true).assertDoesNotExist()
        }
        compose.runOnIdle {
            assertEquals(listOf("GitHub", "Google"), requests)
            view.clear()
        }
    }

    @Test
    fun sharedSettingsNavigationBlocksBusyAndClosedCallbacks() {
        lateinit var view: com.fairuniversal.offlineotp.ui.host.VaultPageComposeView
        var backs = 0
        var selections = 0
        val groups = listOf(com.fairuniversal.offlineotp.ui.portable.PortableToolGroup("Security", listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableToolItem("example", "Security option"))))
        compose.runOnIdle {
            view = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(
                compose.activity,
                com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS) { selections++ }
            view.onBack = { backs++ }
            view.render(groups, "", busy = false)
            compose.activity.setContentView(view)
        }
        compose.onNodeWithText("Settings").assertExists()
        compose.onNodeWithText("Security option").performClick()
        compose.onNodeWithText("Back").performClick()
        compose.runOnIdle {
            assertEquals(1, selections)
            assertEquals(1, backs)
            view.render(groups, "", busy = true)
            view.selectTool("example")
            view.navigateBack()
            assertEquals(1, selections)
            assertEquals(1, backs)
        }
        compose.onNodeWithText("Back").assertIsNotEnabled()
        compose.onNodeWithText("Security option").assertIsNotEnabled()
        compose.runOnIdle {
            view.clear() // VaultPageComposeView detaches with clear(); there is no close()
            view.render(groups, "", busy = false)
            view.selectTool("example")
            view.navigateBack()
            assertEquals(1, selections)
            assertEquals(1, backs)
        }
        compose.onNodeWithText("Security option").assertDoesNotExist()
    }

    @Test
    fun setupWizardRendersSharedStepsAndGuardsDisposedNavigation() {
        lateinit var view: com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView
        var creates = 0
        val strings = com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings(
            welcomeTitle = "Welcome fixture", welcomeDescription = "",
            passwordTitle = "Credentials fixture", passwordDescription = "",
            passwordLabel = "Password fixture", confirmationLabel = "Confirm fixture",
            createLabel = "Create fixture", restoreLabel = "Restore fixture",
            completionTitle = "Completion fixture", completionMessage = "",
            progressTitle = "Working fixture", progressMessage = "",
            failedTitle = "Failed fixture", doneTitle = "Done fixture", doneMessage = "",
            backLabel = "Previous fixture", nextLabel = "Continue fixture")
        compose.runOnIdle {
            view = com.fairuniversal.offlineotp.ui.host.SetupWizardComposeView(compose.activity, strings,
                com.fairuniversal.offlineotp.ui.unlock.SharedSetupStrings(),
                { _, _ -> null }, {}, { _ -> creates++ }, {})
            compose.activity.setContentView(view)
        }
        // Two steps: the password page and the create-or-restore page. No encryption-type step and
        // no Android-backup step.
        compose.onNodeWithText("1 / 2").assertExists()
        compose.onNodeWithText("Welcome fixture").assertExists()
        compose.onNodeWithText("Continue fixture").performClick()
        compose.onNodeWithText("2 / 2").assertExists()
        compose.onNodeWithText("Completion fixture").assertExists()
        compose.onNodeWithText("Previous fixture").performClick()
        compose.onNodeWithText("1 / 2").assertExists()
        compose.onNodeWithText("Continue fixture").performClick()
        compose.runOnIdle {
            view.render(busy = true, completed = false)
            view.goNext()
            assertEquals(1, view.currentStep())
        }
        compose.onNodeWithText("Previous fixture").assertIsNotEnabled()
        compose.onNodeWithText("Continue fixture").assertIsNotEnabled()
        compose.runOnIdle {
            view.render(busy = false, completed = false)
            view.close()
            view.goNext()
            assertEquals(1, view.currentStep())
            assertEquals(0, creates)
        }
        compose.onNodeWithText("Continue fixture").assertDoesNotExist()
    }

    @Test
    fun aboutTabsRenderHostGeneratedVersionsAndFullLicenseNotices() {
        var taps = 0
        compose.runOnIdle {
            val notices = listOf(com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice(
                "Fixture dependency 1.2.3", "Full fixture license text", "Android test artifact"))
            compose.activity.setContentView(com.fairuniversal.offlineotp.ui.host.AboutScreenComposeView(
                compose.activity, "fixture-build", notices, emptyList(), { true }, { taps++ }, {},
                com.fairuniversal.offlineotp.ui.AndroidAboutStrings.of(compose.activity),
                com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings(
                    back = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.navigationBack(
                        com.fairuniversal.offlineotp.ui.AndroidLocale.of(compose.activity)))))
        }
        compose.onNodeWithText("Version: fixture-build").performClick()
        compose.runOnIdle { assertEquals(1, taps) }
        compose.onNodeWithText("Libraries").performClick()
        compose.onNodeWithText("Fixture dependency 1.2.3").assertExists()
        compose.onNodeWithText("Full fixture license text").assertExists()
        compose.onNodeWithText("Android test artifact").assertExists()
    }


    @Test
    fun confirmedSecretShellDismissalReleasesNativeInputAndRejectsReplay() {
        lateinit var view: com.fairuniversal.offlineotp.ui.host.ConfirmedSecretPreferenceComposeView
        lateinit var form: com.fairuniversal.offlineotp.ui.vault.AuthenticationPasswordForm
        var saves = 0
        compose.runOnIdle {
            // The shell owns no wording of its own: every word comes from the portable entry, which
            // is what these fixtures stand in for. The port is the admission gate, not the policy.
            val entry = com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntry(
                object : com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryPort {
                    override fun generation() = 1L
                    override fun authorized() = true
                }
            ) { word ->
                when (word) {
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.TITLE -> "Credential fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.DESCRIPTION -> "Shared protected fields"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.PASSWORD -> "Password fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.CONFIRMATION -> "Confirm fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.SHOW -> "Show fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.HIDE -> "Hide fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.CONFIRM -> "Save fixture"
                    com.fairuniversal.offlineotp.ui.portable.AuthenticationPasswordEntryText.CANCEL -> "Cancel fixture"
                }
            }
            view = com.fairuniversal.offlineotp.ui.host.ConfirmedSecretPreferenceComposeView(
                compose.activity, entry, blockAccessibility = false, blockAutofill = true,
                onSave = { saves++ }, onDismiss = { view.dismiss() })
            form = view.javaClass.getDeclaredField("form").apply { isAccessible = true }
                .get(view) as com.fairuniversal.offlineotp.ui.vault.AuthenticationPasswordForm
            // Dialog hosts attach to the decor view, which has a lifecycle owner only once the
            // activity has content, as every activity that shows one does.
            compose.activity.setContentView(android.widget.FrameLayout(compose.activity))
            view.show()
        }
        compose.onNodeWithText("Credential fixture").assertExists()
        compose.onNodeWithText("Password fixture").performTextInput("fixture-not-a-vault-secret")
        compose.onNodeWithText("Confirm fixture").performTextInput("fixture-not-a-vault-secret")
        compose.onNodeWithText("Show fixture").performClick()
        compose.runOnIdle { assertEquals(true, form.input.valid); assertEquals(true, form.input.revealed) }
        compose.onNodeWithText("Cancel fixture").performClick()
        compose.runOnIdle {
            // Dismissal closes the form: the fields this shell held are gone with it.
            assertEquals("", form.input.password)
            assertEquals("", form.input.confirmation)
            assertEquals(false, form.input.revealed)
            view.confirm()
            assertEquals(0, saves)
        }
        compose.onNodeWithText("Credential fixture").assertDoesNotExist()
    }

    @Test
    fun settingsFeedbackReplacementKeepsCurrentDismissalAndCloseClearsText() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.VaultPageComposeView
        var first = 0L
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.VaultPageComposeView(
                compose.activity,
                com.fairuniversal.offlineotp.ui.portable.VaultPageBody.SETTINGS) { }
            page.render(emptyList(), "", busy = false)
            compose.activity.setContentView(page)
            first = page.showNotice("Fixture save failed")
        }
        compose.onNodeWithText("Fixture save failed").assertExists()
        compose.runOnIdle {
            page.showNotice("Fixture save failed")
            page.dismissNotice(first)
        }
        compose.onNodeWithText("Fixture save failed").performClick()
        compose.onNodeWithText("Fixture save failed").assertDoesNotExist()
        compose.runOnIdle { page.showNotice("Replacement fixture failure") }
        compose.onNodeWithText("Replacement fixture failure").assertExists()
        compose.runOnIdle { page.clear(); page.showNotice("Late fixture failure") }
        compose.onNodeWithText("Replacement fixture failure").assertDoesNotExist()
        compose.onNodeWithText("Late fixture failure").assertDoesNotExist()
    }

    @Test
    fun biometricOperationDisablesEntryAndPublishesRetryFailureInsideSharedForm() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.BiometricEnableComposeView
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.BiometricEnableComposeView(
                compose.activity, "Biometric fixture", "Confirm fixture", "Fixture password",
                "Fixture enable", "Fixture cancel", { null }, {})
            compose.activity.setContentView(page)
        }
        compose.onNodeWithText("Fixture password").assertIsEnabled()
        compose.runOnIdle { page.updateOperation(true) }
        compose.onNodeWithText("Fixture password").assertIsNotEnabled()
        compose.onNodeWithText("Fixture enable").assertIsNotEnabled()
        compose.onNodeWithText("Fixture cancel").assertIsEnabled()
        compose.runOnIdle { page.updateOperation(false, "Fixture enrolment cancelled") }
        compose.onNodeWithText("Fixture enrolment cancelled").assertExists()
        compose.onNodeWithText("Fixture password").assertIsEnabled()
    }

    @Test
    fun commonAuthenticationTypingDoesNotTriggerAutofillUnlockAndHandoffClears() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView
        lateinit var state: com.fairuniversal.offlineotp.ui.unlock.CredentialInputState
        val submitted = mutableListOf<String>()
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(
                compose.activity, "Auth fixture", "Fixture detail", "Unlock fixture", "Busy fixture",
                "Hardware fixture", "Biometric fixture", "Auth password", "Show fixture", "Hide fixture",
                false, false, onUnlock = { submitted.add(it) }, onAction = {})
            state = page.javaClass.getDeclaredField("credential").apply { isAccessible = true }.get(page) as com.fairuniversal.offlineotp.ui.unlock.CredentialInputState
            page.render(false, false, false, true, true)
            compose.activity.setContentView(page)
        }
        compose.onNodeWithText("Auth password").performTextInput("typed-fixture")
        compose.runOnIdle {
            assertEquals("typed-fixture", state.value)
            assertEquals(emptyList<String>(), submitted)
            assertEquals(true, page.receiveAutofill("autofilled-fixture"))
            assertEquals(listOf("autofilled-fixture"), submitted)
            assertEquals("", state.value)
            assertEquals(false, page.receiveAutofill("duplicate"))
            page.render(false, false, false, false, true)
            assertEquals(false, page.receiveAutofill("background"))
            page.close()
            assertEquals(true, state.closed)
        }
    }

    @Test
    fun authenticationPersistentStatusIsVisibleAndClearsOnRetryAndBackground() {
        lateinit var page: com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView
        compose.runOnIdle {
            page = com.fairuniversal.offlineotp.ui.host.AuthenticationComposeView(
                compose.activity, "Auth fixture", "Fixture detail",
                "Fixture unlock", "Fixture busy", "Fixture hardware", "Fixture biometric",
                "Fixture password", "Show fixture", "Hide fixture", false, false, onUnlock = {}, onAction = {})
            page.render(false, false, true, true)
            compose.activity.setContentView(page)
            page.showFeedback("Fixture biometric failed")
        }
        compose.onNodeWithText("Fixture biometric failed").assertExists()
        compose.onNodeWithText("Fixture biometric").performClick()
        compose.onNodeWithText("Fixture biometric failed").assertDoesNotExist()
        compose.runOnIdle {
            page.render(false, false, true, true)
            page.showFeedback("Fixture cancelled")
        }
        compose.onNodeWithText("Fixture cancelled").assertExists()
        compose.runOnIdle { page.render(false, false, true, false) }
        compose.onNodeWithText("Fixture cancelled").assertDoesNotExist()
        compose.runOnIdle { page.close(); page.showFeedback("Late fixture failure") }
        compose.onNodeWithText("Late fixture failure").assertDoesNotExist()
    }

}
