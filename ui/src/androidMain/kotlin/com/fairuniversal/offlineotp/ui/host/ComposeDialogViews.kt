package com.fairuniversal.offlineotp.ui.host

import com.fairuniversal.offlineotp.ui.vault.EntryActionSurface
import com.fairuniversal.offlineotp.ui.vault.EntryActionSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.ActionChooserSurface
import com.fairuniversal.offlineotp.ui.vault.ActionChooserSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurface
import com.fairuniversal.offlineotp.ui.vault.PasswordChangeSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.ConfirmationSurface
import com.fairuniversal.offlineotp.ui.vault.ConfirmationSurfaceContent

import com.fairuniversal.offlineotp.ui.vault.ImportSurface
import com.fairuniversal.offlineotp.ui.vault.ImportSurfaceContent

import android.app.Activity
import android.graphics.Bitmap
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.theme.ForestTheme
import com.fairuniversal.offlineotp.ui.vault.HardwareSurface
import com.fairuniversal.offlineotp.ui.vault.AboutStrings
import com.fairuniversal.offlineotp.ui.vault.ArchiveExportDialog
import com.fairuniversal.offlineotp.ui.vault.ArchiveExportStrings
import com.fairuniversal.offlineotp.ui.vault.AutoLockOptions
import com.fairuniversal.offlineotp.ui.vault.AutoLockStrings
import com.fairuniversal.offlineotp.ui.vault.HardwareCopyStrings
import com.fairuniversal.offlineotp.ui.vault.StorageLocationStrings
import com.fairuniversal.offlineotp.ui.unlock.HardwareUnlockStrings
import com.fairuniversal.offlineotp.ui.vault.SharedProgressStrings
import com.fairuniversal.offlineotp.ui.vault.PreferencesExportStrings
import com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings
import com.fairuniversal.offlineotp.ui.unlock.SetupAdvance
import com.fairuniversal.offlineotp.ui.unlock.SetupWizardState
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupStrings
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardScreen
import com.fairuniversal.offlineotp.ui.unlock.SharedSetupWizardStrings
import com.fairuniversal.offlineotp.ui.vault.BackupDialogStrings
import com.fairuniversal.offlineotp.ui.vault.BusyProgressDialog
import com.fairuniversal.offlineotp.ui.vault.SharedCardLayoutStrings
import com.fairuniversal.offlineotp.ui.vault.CheckboxConfirmationDialog
import com.fairuniversal.offlineotp.ui.vault.EmailDetailsDialog
import com.fairuniversal.offlineotp.ui.vault.EmailDialogStrings
import com.fairuniversal.offlineotp.ui.vault.EmailImportDialog
import com.fairuniversal.offlineotp.ui.vault.EmailImportStrings
import com.fairuniversal.offlineotp.ui.vault.SharedEmailDetailsStrings
import com.fairuniversal.offlineotp.ui.vault.EmailPasswordDialog
import com.fairuniversal.offlineotp.ui.vault.EmailPasswordInput
import com.fairuniversal.offlineotp.ui.vault.EmailSettingsDialog
import com.fairuniversal.offlineotp.ui.vault.EmailSettingsInput
import com.fairuniversal.offlineotp.ui.vault.TransferSurface
import com.fairuniversal.offlineotp.ui.vault.TransferSurfaceContent
import com.fairuniversal.offlineotp.ui.vault.EntryConfirmationDialog
import com.fairuniversal.offlineotp.ui.vault.HardwareSurfaceContent
import com.fairuniversal.offlineotp.ui.vault.HardwareOathDialogStrings
import com.fairuniversal.offlineotp.ui.vault.HideableDialog
import com.fairuniversal.offlineotp.ui.vault.MultiChoiceSelectionDialog
import com.fairuniversal.offlineotp.ui.vault.PasswordChangeStrings
import com.fairuniversal.offlineotp.ui.vault.PasswordExportDialog
import com.fairuniversal.offlineotp.ui.vault.PasswordExportStrings
import com.fairuniversal.offlineotp.ui.vault.PasswordImportDialog
import com.fairuniversal.offlineotp.ui.vault.PreferencesImportDialog
import com.fairuniversal.offlineotp.ui.vault.PreferencesImportStrings
import com.fairuniversal.offlineotp.ui.vault.SharedThumbnailPickerStrings
import com.fairuniversal.offlineotp.ui.vault.SharedPasswordImportStrings
import com.fairuniversal.offlineotp.ui.vault.SettingsSurface
import com.fairuniversal.offlineotp.ui.vault.SettingsSurfaceContent
import com.fairuniversal.offlineotp.ui.vault.ThumbnailPickerDialog
import com.fairuniversal.offlineotp.ui.vault.UriImportDialog
import com.fairuniversal.offlineotp.ui.vault.UriImportStrings
import com.fairuniversal.offlineotp.ui.vault.VaultArtwork
/**
 * Android hosts for shared Compose dialogs that are also used by the desktop and iOS clients.
 *
 * A Material 3 `AlertDialog` already owns its own platform window. These hosts therefore do not
 * wrap the form in another native window: they attach an invisible composition to the Activity
 * decor and let the shared form own the visible prompt. The host keeps only a `dismiss()` command
 * for native lifecycle/lock handling; every form callback goes back to the app, which must
 * re-check the live session before acting. No secret, key or vault entry is retained in the view.
 *
 * `DisposeOnDetachedFromWindow` is deliberate: the composition is removed when the host is
 * dismissed or the Activity window goes away, so it cannot outlive the session that opened it.
 */
abstract class ComposeDialogHost(private val activity: Activity) : AbstractComposeView(activity) {

    private var attachedTo: ViewGroup? = null
    private var dismissListener: (() -> Unit)? = null
    var dismissals: Int = 0
        private set

    /** Registers a callback fired when [dismiss] detaches an open composition. */
    fun setOnDismissListener(listener: () -> Unit) {
        dismissListener = listener
    }

    /** Adds the composition to the Activity window. Calling it twice is harmless. */
    fun show() {
        val decor = attachedTo ?: (activity.getWindow().decorView as? ViewGroup ?: return)
        if (attachedTo == null) {
            decor.addView(this, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ))
            attachedTo = decor
        }
    }

    /** Removes the composition, which also closes the shared dialog's own window. */
    fun dismiss() {
        dismissals++
        val hadAttachment = attachedTo != null
        attachedTo?.removeView(this)
        attachedTo = null
        val listener = dismissListener
        dismissListener = null
        if (hadAttachment || listener != null) {
            listener?.invoke()
        }
    }
}

/** Shared biometric-enable password form; the host owns verification and key-store access. */
class BiometricEnableComposeView(
    activity: Activity,
    private val title: String,
    private val detail: String,
    private val passwordLabel: String,
    private val confirmLabel: String,
    private val cancelLabel: String,
    private val onConfirm: (String) -> String?,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    private var busy by mutableStateOf(false)
    private var operationError by mutableStateOf<String?>(null)

    fun updateOperation(pending: Boolean, error: String? = null) {
        if (dismissals > 0) return
        busy = pending
        operationError = error
    }

    fun submitPassword(password: String): String? {
        if (dismissals > 0 || busy) return null
        operationError = null
        return onConfirm(password)
    }

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            SettingsSurfaceContent(SettingsSurface.Biometric(
                inputKey = this,
                title = title,
                detail = detail,
                passwordLabel = passwordLabel,
                confirmLabel = confirmLabel,
                cancelLabel = cancelLabel,
                initialError = null,
                onConfirm = ::submitPassword,
                onDismiss = onDismiss,
                busy = busy,
                operationError = operationError
            ))
        }
    }
}

/** Shared delete confirmation; the host resolves the pending entry again before removing it. */
class DeleteConfirmationComposeView(
    activity: Activity,
    private val title: String,
    private val message: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onConfirm: () -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ConfirmationSurfaceContent(ConfirmationSurface.Message(
                title = title,
                message = message,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                onConfirm = onConfirm,
                onDismiss = onDismiss
            ))
        }
    }
}

/** Android lifetime/effect seam for the common Thunderbird-preview policy. */
class ThunderbirdImportComposeView(
    activity: Activity,
    private val count: Int,
    private val strings: com.fairuniversal.offlineotp.ui.vault.ThunderbirdImportStrings,
    private val onConfirm: () -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {
    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ImportSurfaceContent(ImportSurface.Thunderbird(
                busy = false, count = count, failed = false,
                onConfirm = onConfirm, onDismiss = onDismiss, strings = strings
            ))
        }
    }
}

/** Shared mOTP entry PIN dialog; the host re-resolves the live entry before persisting. */
class PinEntryComposeView(
    activity: Activity,
    private val title: String,
    private val inputLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val initialPin: String,
    private val onSubmit: (String) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: SharedProgressStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.Pin(
                entryId = 0L,
                title = title,
                inputLabel = inputLabel,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                maxLength = InputPolicy.MAX_TAG_CHARS,
                initialValue = initialPin,
                onSubmit = onSubmit,
                onDismiss = onDismiss,
                inputKey = this@PinEntryComposeView,
                strings = strings
            ))
        }
    }
}

/** Shared HOTP counter editor; validation stays host-supplied. */
class CounterEntryComposeView(
    activity: Activity,
    private val initialCounter: String,
    private val title: String,
    private val inputLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val isValid: (String) -> Boolean,
    private val onSubmit: (String) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: SharedProgressStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.Number(
                inputKey = this@CounterEntryComposeView,
                initialCounter = initialCounter,
                title = title,
                inputLabel = inputLabel,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                isValid = isValid,
                onSubmit = onSubmit,
                onDismiss = onDismiss,
                strings = strings
            ))
        }
    }
}

/** Shared thumbnail picker; images load lazily through the host's bounded bitmap loader. */
class ThumbnailPickerComposeView(
    activity: Activity,
    private val title: String,
    private val selected: String?,
    private val unchangedLabel: String,
    private val strings: SharedThumbnailPickerStrings,
    artworkLoader: ((String) -> Bitmap?)? = null,
    private val onSelect: (String?) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    private val artwork: VaultArtwork? = artworkLoader?.let { loader ->
        VaultArtwork { name -> loader(name)?.asImageBitmap() }
    }

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ThumbnailPickerDialog(
                title = title,
                selected = selected,
                artwork = artwork,
                unchangedLabel = unchangedLabel,
                onSelect = onSelect,
                onDismiss = onDismiss,
                strings = strings
            )
        }
    }
}

/** Shared tag picker and creator; host commits validated tags to the live entry. */
class TagsComposeView(
    activity: Activity,
    private val title: String,
    private val newTagLabel: String,
    private val addTagLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val initialStates: Map<String, Boolean>,
    private val tagCounts: Map<String, Int>,
    private val onTagCreated: (String) -> Unit,
    private val onSelectionConfirmed: (Map<String, Boolean>) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.Tags(
                inputKey = this@TagsComposeView,
                initialStates = initialStates,
                onTagCreated = onTagCreated,
                onSelectionConfirmed = onSelectionConfirmed,
                onDismiss = onDismiss,
                title = title,
                newTagLabel = newTagLabel,
                addTagLabel = addTagLabel,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                maxTagChars = InputPolicy.MAX_TAG_CHARS,
                tagCounts = tagCounts
            ))
        }
    }
}

/** Shared dismissible warning with a persistent "don't show again" setting callback. */
class HideableNoticeComposeView(
    activity: Activity,
    private val title: String,
    private val message: String,
    private val dontShowAgainLabel: String,
    private val confirmLabel: String,
    private val initialHidden: Boolean,
    private val onHiddenChanged: (Boolean) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ConfirmationSurfaceContent(ConfirmationSurface.Hideable(
                inputKey = this@HideableNoticeComposeView,
                title = title,
                message = message,
                dontShowAgainLabel = dontShowAgainLabel,
                confirmLabel = confirmLabel,
                initialHidden = initialHidden,
                onHiddenChanged = onHiddenChanged,
                onDismiss = onDismiss
            ))
        }
    }
}

/** Shared chooser for named entry fields or import options; never holds secret values. */
class EntryCopyComposeView(
    activity: Activity,
    private val title: String,
    private val cancelLabel: String,
    private val fields: List<String>,
    private val onSelect: (Int) -> Unit,
    private val onDismiss: () -> Unit,
    private val message: String? = null
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ActionChooserSurfaceContent(ActionChooserSurface(
                fields = fields,
                onSelect = onSelect,
                onDismiss = onDismiss,
                title = title,
                cancelLabel = cancelLabel,
                message = message
            ))
        }
    }
}

/** Shared FairEmail connection-details dialog; rows are computed on demand by the host. */
class EmailDetailsComposeView(
    activity: Activity,
    private val rowsProvider: (Boolean) -> List<EmailMaterial.Detail>?,
    private val onDismiss: () -> Unit,
    private val onEditSettings: (() -> Unit)? = null,
    private val onEditPasswords: (() -> Unit)? = null,
    private val strings: SharedEmailDetailsStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        var secretsVisible by remember { mutableStateOf(false) }
        ForestTheme {
            EmailDetailsDialog(
                rows = rowsProvider(secretsVisible),
                secretsVisible = secretsVisible,
                onToggleSecrets = { secretsVisible = !secretsVisible },
                onDismiss = onDismiss,
                onEditSettings = onEditSettings,
                onEditPasswords = onEditPasswords,
                strings = strings
            )
        }
    }
}

/** Shared non-secret email connection & sender identity settings dialog for Android. */
class EmailSettingsComposeView(
    activity: Activity,
    private val initial: EmailSettingsInput,
    private val onSubmit: (EmailSettingsInput) -> String?,
    private val onDismiss: () -> Unit,
    private val strings: EmailDialogStrings = EmailDialogStrings()
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        var errorText by remember { mutableStateOf<String?>(null) }
        ForestTheme {
            EmailSettingsDialog(
                inputKey = initial,
                initial = initial,
                failed = errorText != null,
                errorText = errorText,
                strings = strings,
                onSubmit = { input ->
                    val error = onSubmit(input)
                    if (error == null) onDismiss() else errorText = error
                },
                onDismiss = onDismiss
            )
        }
    }
}

/** Shared masked credential-only email password/token editor dialog for Android. */
class EmailPasswordComposeView(
    activity: Activity,
    private val initial: EmailPasswordInput,
    private val onSubmit: (EmailPasswordInput) -> String?,
    private val onDismiss: () -> Unit,
    private val strings: EmailDialogStrings = EmailDialogStrings()
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        var errorText by remember { mutableStateOf<String?>(null) }
        ForestTheme {
            EmailPasswordDialog(
                inputKey = initial,
                initial = initial,
                failed = errorText != null,
                errorText = errorText,
                strings = strings,
                onSubmit = { input ->
                    val error = onSubmit(input)
                    if (error == null) onDismiss() else errorText = error
                },
                onDismiss = onDismiss
            )
        }
    }
}

/** Shared read-only entry detail dialog. */
class EntryDetailsComposeView(
    activity: Activity,
    private val title: String,
    private val body: String,
    private val confirmLabel: String,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.Details(
                title = title,
                body = body,
                confirmLabel = confirmLabel,
                onDismiss = onDismiss
            ))
        }
    }
}

/** Shared FairEmail encrypted backup password prompt; host owns and zeroes the staged bytes. */
class EmailImportPasswordComposeView(
    activity: Activity,
    private val onRead: (String) -> Boolean,
    private val onDismiss: () -> Unit,
    private val strings: EmailImportStrings
) : ComposeDialogHost(activity) {

    private var failed by mutableStateOf(false)
    private var consumed = false

    fun readPassword(password: String) {
        if (consumed || dismissals > 0) return
        // Revoke reentrant/repeated success callbacks; a failed read explicitly permits retry.
        consumed = true
        val succeeded = onRead(password)
        if (!succeeded && dismissals == 0) { consumed = false; failed = true }
    }

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ImportSurfaceContent(ImportSurface.Email(
                inputKey = this@EmailImportPasswordComposeView,
                busy = false,
                count = null,
                failed = failed,
                onRead = ::readPassword,
                onConfirm = {},
                onDismiss = onDismiss,
                strings = strings
            ))
        }
    }
}

/** Shared multi-choice checklist dialog for account/record export selection. */
open class MultiChoiceSelectionComposeView(
    activity: Activity,
    private val title: String,
    private val message: String,
    val items: List<String>,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onConfirm: (Set<Int>) -> Unit,
    private val onDismiss: () -> Unit,
    val initialSelected: Set<Int> = emptySet(),
    private val allowEmpty: Boolean = false,
    private val strings: SharedProgressStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    /** Direct entry point for headless host checks while Compose stubs remain inert. */
    open fun confirmSelection(selected: Set<Int>) {
        onConfirm(selected)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ConfirmationSurfaceContent(ConfirmationSurface.MultiChoice(
                inputKey = this@MultiChoiceSelectionComposeView,
                title = title,
                message = message,
                items = items,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                initialSelected = initialSelected,
                allowEmpty = allowEmpty,
                strings = strings
            ))
        }
    }
}

/** Shared QR-code presentation dialog; detaches on vault lock so the bitmap never lingers. */
class QrCodeComposeView(
    activity: Activity,
    private val title: String,
    bitmap: Bitmap,
    private val confirmLabel: String,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    private val qrBitmap = bitmap.asImageBitmap()

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.QrBitmap(
                title = title,
                qrBitmap = qrBitmap,
                confirmLabel = confirmLabel,
                onDismiss = onDismiss
            ))
        }
    }
}

/** Shared two-button confirmation dialog with an explicit checkbox option (e.g. hardware touch). */
class CheckboxConfirmationComposeView(
    activity: Activity,
    private val title: String,
    private val message: String,
    private val checkboxLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onConfirm: (Boolean) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ConfirmationSurfaceContent(ConfirmationSurface.Option(
                inputKey = this@CheckboxConfirmationComposeView,
                title = title,
                message = message,
                checkboxLabel = checkboxLabel,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                onConfirm = onConfirm,
                onDismiss = onDismiss
            ))
        }
    }
}

/** Shared password prompt for encrypted backup restore; never saves password state. */
class EncryptedRestorePasswordComposeView(
    activity: Activity,
    private val onDecode: (String) -> Unit,
    private val onDismiss: () -> Unit,
    private val decodeDescription: String? = null,
    private val onDecodeSelected: ((String, String) -> Unit)? = null,
    private val strings: BackupDialogStrings = BackupDialogStrings()
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            TransferSurfaceContent(TransferSurface.Restore(
                inputKey = this@EncryptedRestorePasswordComposeView,
                busy = false,
                count = null,
                failed = false,
                onDecode = onDecode,
                onDecodeSelected = onDecodeSelected?.let { callback -> { password, format ->
                    if (dismissals == 0) callback(password, format)
                } },
                onConfirm = {},
                onDismiss = onDismiss,
                decodeDescription = decodeDescription,
                strings = strings
            ))
        }
    }
}

/** Shared portable-preferences import confirmation host; displays parsed setting counts before applying. */
class PreferencesImportComposeView(
    activity: Activity,
    private val count: Int,
    private val skipped: Int,
    private val applyDetail: String,
    private val onConfirm: () -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: PreferencesImportStrings
) : ComposeDialogHost(activity) {

    private var consumed = false
    fun confirm() {
        if (consumed || dismissals > 0) return
        consumed = true
        onConfirm()
    }
    fun cancel() {
        if (consumed || dismissals > 0) return
        consumed = true
        onDismiss()
    }

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            ImportSurfaceContent(ImportSurface.Preferences(
                busy = false,
                count = count,
                skipped = skipped,
                failed = false,
                onConfirm = ::confirm,
                onDismiss = ::cancel,
                platformName = "Android",
                applyDetail = applyDetail,
                strings = strings
            ))
        }
    }
}

/** Shared confirmed-password prompt for encrypted backup export; enforces minimum length and never saves secret state. */
class EncryptedExportComposeView(
    activity: Activity,
    private val minPasswordLength: Int,
    private val tooShortMessage: String,
    private val onConfirm: (String) -> String?,
    private val onDismiss: () -> Unit,
    private val onSnapshot: (() -> Unit)? = null,
    private val onMigrateAndSnapshot: ((String) -> Unit)? = null,
    private val strings: BackupDialogStrings = BackupDialogStrings(),
    private val invalidCharacterMessage: String = tooShortMessage
) : ComposeDialogHost(activity) {

    private var errorMessage by mutableStateOf<String?>(null)

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            TransferSurfaceContent(TransferSurface.BackupExport(
                inputKey = this@EncryptedExportComposeView,
                busy = false,
                error = errorMessage,
                onSubmit = { first, second ->
                    errorMessage = when {
                        first.length < minPasswordLength -> tooShortMessage
                        first != second -> tooShortMessage
                        com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(first) ||
                            com.fairuniversal.offlineotp.domain.UnicodeSurrogates.hasUnpairedSurrogates(second) -> invalidCharacterMessage
                        else -> onConfirm(first)
                    }
                },
                onDismiss = onDismiss,
                onSnapshot = onSnapshot?.let { callback -> { if (dismissals == 0) callback() } },
                onMigrateAndSnapshot = onMigrateAndSnapshot?.let { callback -> { password -> if (dismissals == 0) callback(password) } },
                strings = strings
            ))
        }
    }
}

/** Shared OTP/migration URI import prompt; masks seed URIs and keeps session validation in the host. */
class UriImportComposeView(
    activity: Activity,
    private val onChooseImage: (() -> Unit)? = null,
    private val onSubmit: (uri: String, allowAdditional: Boolean) -> String?,
    private val onDismiss: () -> Unit,
    private val onScanCamera: (() -> Unit)? = null,
    private val strings: UriImportStrings
) : ComposeDialogHost(activity) {

    private var statusMessage by mutableStateOf<String?>(null)
    var collectingBatch by mutableStateOf(false)

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.UriImportFlowContent(ImportSurface.Uri(
                inputKey = this@UriImportComposeView,
                message = statusMessage,
                collecting = collectingBatch,
                onChooseImage = onChooseImage,
                onScanCamera = onScanCamera,
                onSubmit = { uri, allowAdditional ->
                    statusMessage = onSubmit(uri, allowAdditional)
                },
                onDismiss = onDismiss,
                strings = strings
            ))
        }
    }
}

/** Shared browser/password-file import preview and mode chooser; host owns file bytes and install. */
class PasswordImportComposeView(
    activity: Activity,
    private val onRead: (PasswordImport.Mode) -> Int?,
    private val onConfirm: () -> Boolean,
    private val onDismiss: () -> Unit,
    private val strings: SharedPasswordImportStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        var count by remember { mutableStateOf<Int?>(null) }
        var failed by remember { mutableStateOf(false) }
        ForestTheme {
            PasswordImportDialog(
                inputKey = this@PasswordImportComposeView,
                busy = false,
                count = count,
                failed = failed,
                onRead = { mode ->
                    val parsed = onRead(mode)
                    if (parsed != null) {
                        count = parsed
                        failed = false
                    } else {
                        count = null
                        failed = true
                    }
                },
                onConfirm = {
                    if (!onConfirm()) failed = true
                },
                onDismiss = onDismiss,
                strings = strings
            )
        }
    }
}

/** Shared browser-CSV snapshot group chooser; only dialect/column group counts enter the UI. */
class PasswordExportComposeView(
    activity: Activity,
    private val groups: List<String>,
    private val foreign: Int,
    private val archives: Int,
    private val onSelect: (Int) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: PasswordExportStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            TransferSurfaceContent(TransferSurface.Password(
                groups = groups,
                foreign = foreign,
                archives = archives,
                onSelect = onSelect,
                onDismiss = onDismiss,
                strings = strings
            ))
        }
    }
}

/** Shared stored-archive chooser; labels identify entries while secret bytes remain in the host. */
class ArchiveExportComposeView(
    activity: Activity,
    private val labels: List<String>,
    private val onSelect: (Int) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: ArchiveExportStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            TransferSurfaceContent(TransferSurface.Archive(
                labels = labels,
                onSelect = onSelect,
                onDismiss = onDismiss,
                strings = strings
            ))
        }
    }
}

/** Shared two-step hardware seed-export chooser and confirmation; owns no vault Entry references. */
class HardwareCopyComposeView(
    activity: Activity,
    val labels: List<String>,
    private val transportNotice: String,
    private val requireTouchLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onConfirm: (index: Int, pin: CharArray, requireTouch: Boolean) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: HardwareCopyStrings
) : ComposeDialogHost(activity) {

    var selectedIndex by mutableStateOf(-1)
        private set
    var selecting by mutableStateOf(true)
        private set

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    fun selectEntry(index: Int) {
        if (index !in labels.indices) return
        selectedIndex = index
        selecting = false
    }

    fun confirmSelected(pin: CharArray = CharArray(0),
                        requireTouch: Boolean = com.fairuniversal.offlineotp.ui.vault.DEFAULT_HARDWARE_COPY_REQUIRE_TOUCH) {
        if (selecting || selectedIndex !in labels.indices) {
            pin.fill('\u0000')
            return
        }
        onConfirm(selectedIndex, pin, requireTouch)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            HardwareSurfaceContent(HardwareSurface.Copy(
                inputKey = this@HardwareCopyComposeView,
                labels = labels,
                selected = selectedIndex,
                selecting = selecting,
                confirming = !selecting && selectedIndex in labels.indices,
                message = null,
                onSelect = ::selectEntry,
                // The checkbox path below owns the choice; this fallback copies with the shared default.
                onSubmit = { pin -> confirmSelected(pin) },
                onDismiss = onDismiss,
                transportNotice = transportNotice,
                requireTouchLabel = requireTouchLabel,
                confirmLabel = confirmLabel,
                dismissLabel = dismissLabel,
                onSubmitWithTouch = { pin, requireTouch -> confirmSelected(pin, requireTouch) },
                strings = strings
            ))
        }
    }
}


/** Shared read-only vault storage directory and managed-filenames summary dialog. */
class StorageLocationComposeView(
    activity: Activity,
    val directory: String,
    val filenames: List<String>,
    private val title: String? = null,
    private val guidance: List<String>? = null,
    private val onDismiss: () -> Unit,
    private val strings: StorageLocationStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            SettingsSurfaceContent(SettingsSurface.Storage(
                directory = directory,
                filenames = filenames,
                onDismiss = onDismiss,
                title = title,
                guidance = guidance,
                strings = strings
            ))
        }
    }
}

/** Shared modal progress/status dialog (non-dismissible unless [cancelLabel] and [onCancel] are provided). */
class BusyProgressComposeView(
    activity: Activity,
    val title: String,
    val message: String,
    val cancelLabel: String? = null,
    private val onCancel: (() -> Unit)? = null
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            BusyProgressDialog(
                title = title,
                message = message,
                cancelLabel = cancelLabel,
                onCancel = if (onCancel != null) {
                    {
                        onCancel.invoke()
                        dismiss()
                    }
                } else null
            )
        }
    }
}

/** Shared FIDO2 hardware-unlock enrollment confirmation & optional FIDO PIN dialog. */
class HardwareEnrollmentComposeView(
    activity: Activity,
    val title: String,
    val warningMessage: String,
    val pinLabel: String,
    val confirmLabel: String,
    val dismissLabel: String,
    private val onConfirm: (CharArray) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            HardwareSurfaceContent(HardwareSurface.Enrollment(
                inputKey = this,
                busy = false,
                result = null,
                onSubmit = onConfirm,
                onDismiss = onDismiss,
                title = title,
                primaryWarning = warningMessage,
                hideSecondaryWarning = true,
                pinLabel = pinLabel,
                submitLabel = confirmLabel,
                cancelLabel = dismissLabel
            ))
        }
    }
}

/** Shared vault card layout, countdown, thumbnail, and tap-gesture configuration dialog. */
class CardDisplayComposeView(
    activity: Activity,
    val current: PortableCardDisplaySelection,
    private val failed: Boolean = false,
    private val onSave: (PortableCardDisplaySelection) -> Unit,
    private val onDismiss: () -> Unit,
    /** The dialog's words; this module cannot read `R.string`, so the host passes its mapper. */
    private val strings: SharedCardLayoutStrings = SharedCardLayoutStrings()
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    private val surface = SettingsSurface.CardDisplay(
        inputKey = this, current = current, failed = failed,
        onSave = onSave, onDismiss = onDismiss, allowDefaultGrouping = false,
        minimizeOnCopySupported = true, strings = strings)

    /** Direct entry point for headless host checks while Compose stubs remain inert. */
    fun saveSelection(selection: PortableCardDisplaySelection) = surface.save(selection)

    @Composable
    override fun Content() {
        ForestTheme { SettingsSurfaceContent(surface) }
    }
}

/** Shared inactivity auto-lock timeout & background-relock selector backed by [AutoLockOptions.seconds]. */
class AutoLockComposeView(
    activity: Activity,
    val currentSeconds: Int,
    val relockOnBackground: Boolean = false,
    private val failed: Boolean = false,
    private val onSave: (Int, Boolean) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: AutoLockStrings
) : ComposeDialogHost(activity) {

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    /** Direct entry point for headless host checks while Compose stubs remain inert. */
    fun saveTimeout(seconds: Int, backgroundRelock: Boolean = relockOnBackground) {
        onSave(seconds, backgroundRelock)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            SettingsSurfaceContent(SettingsSurface.AutoLock(
                inputKey = this,
                currentSeconds = currentSeconds,
                failed = failed,
                onSave = onSave,
                onDismiss = onDismiss,
                relockOnBackground = relockOnBackground,
                strings = strings
            ))
        }
    }
}

/** Shared vault password rekey request backed by [PasswordChangeSurface]. */
class PasswordChangeComposeView(
    activity: Activity,
    private val maxFieldChars: Int = InputPolicy.MAX_TEXT_CHARS,
    private val requiresUnlock: Boolean = false,
    private val onSubmit: (String, String, String) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: PasswordChangeStrings
) : ComposeDialogHost(activity) {

    var busy: Boolean by mutableStateOf(false)
        private set
    var result: String? by mutableStateOf(null)
        private set
    var invalid: Boolean by mutableStateOf(false)
        private set
    var errorText: String? by mutableStateOf(null)
        private set
    private var revision: Int by mutableStateOf(0)

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    fun updateState(
        busy: Boolean = this.busy,
        result: String? = this.result,
        invalid: Boolean = this.invalid,
        errorText: String? = this.errorText,
        resetFields: Boolean = false
    ) {
        this.busy = busy
        this.result = result
        this.invalid = invalid
        this.errorText = errorText
        if (resetFields) revision++
    }

    /** Direct capability seam for headless host checks while Compose stubs remain inert.
     * Deliberately bypasses form readiness to exercise the effect adapter's input rejection.
     * Rendered UI submits only through PasswordChangeSurface.Form's admission policy.
     */
    fun submitPasswordChange(current: String, next: String, confirmation: String) {
        if (!busy && result == null) {
            onSubmit(current, next, confirmation)
        }
    }

    @Composable
    override fun Content() {
        ForestTheme {
            PasswordChangeSurfaceContent(PasswordChangeSurface.Form(
                inputKey = this to revision,
                busy = busy,
                result = result,
                invalid = invalid,
                maxFieldChars = maxFieldChars,
                requiresUnlock = requiresUnlock,
                errorText = errorText,
                onSubmit = onSubmit,
                onDismiss = { if (!busy) onDismiss() },
                strings = strings
            ))
        }
    }
}



/** Dedicated settings-export disclosure; no settings bytes or passwords enter Compose state. */
class PreferencesExportComposeView(
    activity: Activity,
    private val detail: String,
    private val onConfirm: (Boolean) -> Unit,
    private val onDismiss: () -> Unit,
    private val exportStrings: PreferencesExportStrings,
    private val strings: SharedProgressStrings
) : ComposeDialogHost(activity) {
    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }

    @Composable
    override fun Content() {
        ForestTheme {
            TransferSurfaceContent(TransferSurface.Preferences(
                inputKey = this,
                detail = detail,
                allowBackupPassword = true,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                strings = exportStrings,
                progress = strings
            ))
        }
    }
}

/**
 * The Android page for a whole-screen surface: settings and backups.
 *
 * Both activities mount this one view. They differ in the rows the contract's page body gives them
 * and in the actions those rows dispatch, not in how a page is built: the frame, the Back row, the
 * rows and the section headings are the shared page content the desktop draws in its window, in the
 * same composable — the words come from the same catalogue every Compose host reads, in the
 * activity's own locale (the per-app override included, because the activity builds its context
 * from [android.content.res.Configuration] the host already wraps). The activity publishes only
 * non-secret presentation values.
 */
class VaultPageComposeView(
    context: android.content.Context,
    private val body: com.fairuniversal.offlineotp.ui.portable.VaultPageBody,
    private val onSelectTool: (String) -> Unit
) : AbstractComposeView(context), NoticePage {
    var onBack: (() -> Unit)? = null
    fun navigateBack() { if (!closed && !busy) onBack?.invoke() }
    private var locale by mutableStateOf<String?>(null)
    private var groups by mutableStateOf(emptyList<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>())
    private var warning by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var notice by mutableStateOf("")
    private var noticeRevision by mutableStateOf(0L)
    private var closed = false

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        isSaveEnabled = false
    }

    override fun showNotice(message: String): Long {
        if (!closed) { noticeRevision++; notice = message }
        return noticeRevision
    }

    override fun dismissNotice(revision: Long) {
        if (!closed && revision == noticeRevision) { notice = ""; noticeRevision++ }
    }

    /** Publish the rows, the warning and the busy state, in the activity's own locale. */
    fun render(groups: List<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>,
               warning: String = "", busy: Boolean, locale: String? = null) {
        if (closed) return
        this.locale = locale
        this.groups = groups
        this.warning = warning
        this.busy = busy
    }

    fun selectTool(key: String) {
        if (closed || busy || groups.flatMap { it.items }.none { it.key == key && it.enabled && it.interactive }) return
        onSelectTool(key)
    }

    /** Detach from the activity: a closed page must not keep a row or a notice alive. */
    fun clear(message: String = "") {
        closed = true
        notice = ""
        noticeRevision++
        groups = emptyList()
        warning = message
        busy = false
    }

    @Composable
    override fun Content() {
        ForestTheme {
            val revision = noticeRevision
            com.fairuniversal.offlineotp.ui.vault.SharedFeedbackPage(notice, { dismissNotice(revision) }) {
                // The shared page owns its frame, including Back; the host only supplies the on-back.
                com.fairuniversal.offlineotp.ui.vault.VaultSecondaryPageContent(
                    body = body,
                    groups = groups,
                    onSelectTool = ::selectTool,
                    onBack = { navigateBack() },
                    words = com.fairuniversal.offlineotp.ui.portable.PortablePageChrome.of(locale),
                    busy = busy,
                    locale = locale
                )
            }
        }
    }
}

/** Main-thread frame bridge for the shared hardware page; owns no device or vault authority. */
class HardwareKeysComposeView(
    context: android.content.Context,
    private val onSelectTool: (String, CharArray) -> Unit
) : AbstractComposeView(context) {
    private var title by mutableStateOf("")
    private var introduction by mutableStateOf("")
    private var passwordLabel by mutableStateOf("")
    private var groups by mutableStateOf(emptyList<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>())
    private var status by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var secretEpoch by mutableStateOf(0)
    private var closed = false

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        isSaveEnabled = false
    }

    fun render(title: String, introduction: String, passwordLabel: String,
               groups: List<com.fairuniversal.offlineotp.ui.portable.PortableToolGroup>, status: String, busy: Boolean) {
        if (closed) return
        this.title = title
        this.introduction = introduction
        this.passwordLabel = passwordLabel
        this.groups = groups
        this.status = status
        if (this.busy != busy) secretEpoch++
        this.busy = busy
    }

    fun selectTool(key: String, password: CharArray) {
        try {
            if (closed || busy || groups.flatMap { it.items }.none { it.key == key && it.enabled && it.interactive }) return
            onSelectTool(key, password)
        } finally { password.fill('\u0000') }
    }

    /** Stop clears transient codes and password input; resume may publish a fresh frame. */
    fun clear() {
        groups = emptyList()
        status = ""
        busy = false
        secretEpoch++
    }

    fun close() { clear(); closed = true }

    @Composable
    override fun Content() {
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.SharedHardwareKeysScreen(
                inputKey = secretEpoch, title = title, introduction = introduction, passwordLabel = passwordLabel,
                groups = groups, status = status, busy = busy, onSelectTool = ::selectTool
            )
        }
    }
}

/** Android transport seam for the same FIDO PIN form used by Desktop. */
class HardwareUnlockComposeView(
    activity: Activity,
    private val transportNotice: String? = null,
    private val pinLabel: String? = null,
    private val confirmLabel: String? = null,
    private val error: String?,
    private val onSubmit: (CharArray) -> Unit,
    private val onDismiss: () -> Unit,
    private val strings: HardwareUnlockStrings
) : ComposeDialogHost(activity) {
    private var active = true

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        isSaveEnabled = false
    }

    /** Single-use UI request; PIN ownership never escapes this callback. */
    fun submitPin(pin: CharArray) {
        try {
            if (!active) return
            active = false
            onSubmit(pin)
        } finally { pin.fill('\u0000') }
    }

    fun cancelToPassword() {
        if (!active) return
        active = false
        onDismiss()
    }

    fun close() { active = false; dismiss() }

    @Composable
    override fun Content() {
        ForestTheme {
            HardwareSurfaceContent(HardwareSurface.Unlock(
                busy = false, error = error, inputKey = this,
                transportNotice = transportNotice, pinLabel = pinLabel, confirmLabel = confirmLabel,
                onSubmit = ::submitPin, onDismiss = ::cancelToPassword,
                strings = strings
            ))
        }
    }
}


/** Platform-neutral single-choice preference form with a single-use host callback. */
class SingleChoiceSelectionComposeView(
    activity: Activity,
    private val title: String,
    items: List<String>,
    private val initialSelected: Int,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onConfirm: (Int) -> Unit,
    private val onDismiss: () -> Unit,
    private val message: String = "",
    enabledIndices: Set<Int>? = null
) : ComposeDialogHost(activity) {
    private val permittedIndices = enabledIndices?.toSet()
    private val choices = items.toList()
    private var consumed = false
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }
    fun confirmSelection(index: Int) {
        if (consumed || dismissals > 0 || index !in choices.indices) return
        if (permittedIndices != null && index !in permittedIndices) return
        consumed = true
        onConfirm(index)
    }
    @Composable
    override fun Content() {
        ForestTheme {
            ConfirmationSurfaceContent(ConfirmationSurface.SingleChoice(
                inputKey = this@SingleChoiceSelectionComposeView, title = title, items = choices,
                initialSelected = initialSelected, confirmLabel = confirmLabel, dismissLabel = dismissLabel, message = message, enabledIndices = permittedIndices,
                onConfirm = ::confirmSelection, onDismiss = { if (!consumed) { consumed = true; onDismiss() } }))
        }
    }
}

/** Bounded numeric preference adapter reusing the common numeric form, not a native picker. */
class NumericPreferenceComposeView(
    activity: Activity,
    private val initialValue: Int,
    private val minimum: Int,
    private val maximum: Int,
    private val title: String,
    private val inputLabel: String,
    private val confirmLabel: String,
    private val dismissLabel: String,
    private val onSave: (Int) -> Unit,
    private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {
    private var consumed = false
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }
    fun submitValue(text: String) {
        val value = text.toIntOrNull() ?: return
        if (consumed || dismissals > 0 || value !in minimum..maximum) return
        consumed = true
        onSave(value)
    }
    @Composable
    override fun Content() {
        ForestTheme {
            EntryActionSurfaceContent(EntryActionSurface.Number(inputKey = this@NumericPreferenceComposeView,
                initialCounter = initialValue.toString(), title = title, inputLabel = inputLabel,
                confirmLabel = confirmLabel, dismissLabel = dismissLabel,
                isValid = { it.toIntOrNull()?.let { n -> n in minimum..maximum } == true },
                onSubmit = ::submitValue, onDismiss = { if (!consumed) { consumed = true; onDismiss() } }))
        }
    }
}

/** Single-use bridge for provider options. Resolution and signature enforcement stay native. */

/** Android authentication effects and protection policy; all credential rendering is common. */
class AuthenticationComposeView(context: android.content.Context,
    private val title: String, private val message: String, private val unlockLabel: String,
    private val busyLabel: String, private val hardwareLabel: String, private val biometricLabel: String,
    passwordLabel: String, showLabel: String, hideLabel: String,
    blockAccessibility: Boolean, private val blockAutofill: Boolean,
    private val onUnlock: (String) -> Unit, private val onAction: (String) -> Unit
) : AbstractComposeView(context) {
    private val credential = com.fairuniversal.offlineotp.ui.unlock.CredentialInputState()
    private var feedback by mutableStateOf<String?>(null)
    fun showFeedback(message: String) { if (!closed && hostForeground) feedback = message }
    fun clearFeedback() { feedback = null }
    private var busy by mutableStateOf(false)
    private var hardware by mutableStateOf(false)
    private var biometric by mutableStateOf(false)
    // Do not shadow View.foreground: the protected child also inherits that Drawable property.
    private var hostForeground by mutableStateOf(false)
    private var closed by mutableStateOf(false)
    private var focusRequest by mutableStateOf(0L)
    private var autoUnlockAfterAutofill = false
    private val protectedContent = object : AbstractComposeView(context) {
        init {
            isSaveEnabled = false
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            if (blockAccessibility) setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
            if (blockAutofill) setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
        @Composable override fun Content() {
            ForestTheme {
                com.fairuniversal.offlineotp.ui.unlock.SharedCredentialInput(credential,
                    passwordLabel, showLabel, hideLabel, hostForeground && !busy && !closed, focusRequest,
                    { selectAction("unlock") }, ::receiveAutofill)
            }
        }
    }
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow); isSaveEnabled = false }
    fun render(busy: Boolean, hardware: Boolean, biometric: Boolean, foreground: Boolean,
               autoUnlockAfterAutofill: Boolean = false) {
        if (closed) return
        if (!foreground) { feedback = null; credential.clear() }
        this.busy = busy; this.hardware = hardware; this.biometric = biometric; this.hostForeground = foreground
        this.autoUnlockAfterAutofill = foreground && autoUnlockAfterAutofill && !blockAutofill
    }
    /** This is called only by the common field's autofill semantics, never by ordinary edits. */
    fun receiveAutofill(value: String): Boolean {
        if (closed || !hostForeground || busy || blockAutofill || value.length > com.fairuniversal.offlineotp.ui.portable.PortableInputBounds.MAX_TEXT_CHARS) return false
        credential.change(value)
        if (autoUnlockAfterAutofill) selectAction("unlock")
        return true
    }
    fun clearCredential() { credential.clear() }
    fun requestCredentialFocus() { if (!closed) focusRequest++ }
    fun selectAction(key: String) {
        if (closed || !hostForeground || busy || key !in setOf("unlock", "hardware", "biometric")) return
        if ((key == "hardware" && !hardware) || (key == "biometric" && !biometric)) return
        feedback = null
        busy = true
        if (key == "unlock") {
            val value = credential.take() ?: return
            onUnlock(value)
        } else {
            credential.clear()
            onAction(key)
        }
    }
    fun close() { closed = true; hostForeground = false; feedback = null; credential.close() }
    @Composable override fun Content() {
        if (closed) return
        ForestTheme {
            com.fairuniversal.offlineotp.ui.unlock.StartupSurfaceContent(com.fairuniversal.offlineotp.ui.unlock.StartupSurface.Unlock(
                com.fairuniversal.offlineotp.ui.unlock.UnlockStrings(
                    appTitle = title, unlockAction = unlockLabel, unlocking = busyLabel),
                onSubmit = { selectAction("unlock") },
                title = title, message = message, busy = busy, error = feedback,
                credentialInput = { androidx.compose.ui.viewinterop.AndroidView(factory = { protectedContent }) },
                quickUnlockLabel = hardwareLabel.takeIf { hardware },
                onHardwareUnlock = if (hardware) ({ selectAction("hardware") }) else null,
                onBiometric = if (biometric) ({ selectAction("biometric") }) else null,
                biometricLabel = biometricLabel.takeIf { biometric }))
        }
    }
}

/** Android supplies protection policy, not native credential widgets. */
class ConfirmedSecretPreferenceComposeView(activity: Activity,
    private val title: String, private val description: String, private val confirmLabel: String,
    private val dismissLabel: String, passwordLabel: String, confirmationLabel: String,
    showLabel: String, hideLabel: String, blockAccessibility: Boolean, blockAutofill: Boolean,
    canConfirm: (String, String) -> Boolean,
    private val onSave: (String) -> Unit, private val onDismiss: () -> Unit
) : ComposeDialogHost(activity) {
    private val state = com.fairuniversal.offlineotp.ui.unlock.CredentialPairState(canConfirm)
    // This view is a policy boundary around common Compose, NOT an EditText or another form.
    // Keep it inside the dialog window via AndroidView: the outer activity view's flags would
    // not protect virtual descendants in a separate AlertDialog window.
    private val protectedContent = object : AbstractComposeView(activity) {
        init {
            isSaveEnabled = false
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            if (blockAccessibility) setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS)
            if (blockAutofill) setImportantForAutofill(android.view.View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS)
        }
        @Composable override fun Content() {
            ForestTheme {
                com.fairuniversal.offlineotp.ui.unlock.SharedCredentialPair(state,
                    passwordLabel, confirmationLabel, showLabel, hideLabel, ::confirm)
            }
        }
    }
    init {
        isSaveEnabled = false
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
    }
    fun confirm() {
        if (dismissals > 0) return
        val value = state.take() ?: return
        onSave(value)
    }
    fun releaseInput() { state.close() }
    @Composable override fun Content() {
        if (state.closed) return
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.ConfirmedSecretPreferenceDialog(title, description, confirmLabel, dismissLabel,
                state.valid, ::confirm, { if (!state.closed) { state.close(); onDismiss() } }) {
                androidx.compose.ui.viewinterop.AndroidView(factory = { protectedContent })
            }
        }
    }
}

/** Full-screen shared About content. Android supplies only metadata and external intents. */
class AboutScreenComposeView(
    activity: Activity,
    private val version: String,
    val libraries: List<com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice>,
    private val extraLinks: List<com.fairuniversal.offlineotp.ui.vault.AboutLink>,
    private val onOpenLink: (String) -> Boolean,
    private val onVersionTap: () -> Unit,
    private val onClose: () -> Unit,
    private val strings: AboutStrings,
    private val navigation: SharedNavigationStrings
) : AbstractComposeView(activity), NoticePage {
    private var closed = false
    private var notice by mutableStateOf("")
    private var revision by mutableStateOf(0L)
    override fun showNotice(message: String): Long {
        if (!closed) { revision++; notice = message }
        return revision
    }
    override fun dismissNotice(revision: Long) {
        if (!closed && revision == this.revision) notice = ""
    }
    fun close() { closed = true; notice = ""; revision++ }

    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }
    @Composable override fun Content() {
        ForestTheme {
            val expected = revision
            SettingsSurfaceContent(SettingsSurface.AboutPage(
                version = version, onOpenLink = onOpenLink, libraries = libraries,
                extraLinks = extraLinks, onVersionTap = onVersionTap, onBack = onClose,
                notice = notice, onDismissNotice = { dismissNotice(expected) },
                strings = strings, navigation = navigation))
        }
    }
}

/**
 * The Android host for the shared first-run wizard.
 *
 * The flow, its steps, its gate and its wording are `ui-foundation`'s ([SharedSetupWizardScreen],
 * [SetupWizardState], [SharedSetupWizardStrings]); this class is the platform lifetime around them —
 * a `View` the activity can mount and call — and nothing else. Android supplies a translation, not a
 * different wizard: the desktop and the iPhone mount the same screen.
 */
class SetupWizardComposeView(
    context: android.content.Context,
    private val strings: SharedSetupWizardStrings,
    private val chrome: SharedSetupStrings,
    private val validate: (password: String, confirmation: String) -> String?,
    private val onFinish: () -> Unit,
    private val onCreateVault: (password: String) -> Unit,
    private val onRestore: () -> Unit
) : AbstractComposeView(context) {
    private val state = SetupWizardState(validate)
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow); isSaveEnabled = false }

    /** Publishes provisioning state; the activity calls this after every task transition. */
    fun render(busy: Boolean, completed: Boolean) = state.render(busy, completed)

    /** Publishes restore feedback for the completion step. A non-empty [notice] reports failure. */
    fun renderRestore(restoring: Boolean, notice: String) = state.renderRestore(restoring, notice)

    fun currentStep(): Int = state.currentStep()
    fun passwordSnapshot(): String = state.passwordSnapshot()
    fun changePassword(value: String) = state.changePassword(value)
    fun changeConfirmation(value: String) = state.changeConfirmation(value)
    fun clearCredentials() = state.clearCredentials()
    fun close() = state.close()
    fun goBack() = state.goBack()

    /** Advances, or finishes a completed setup; the shared state decides which. */
    fun goNext() {
        if (state.goNext() == SetupAdvance.FINISH) onFinish()
    }

    /** One action per submission; the shared state refuses a second press. */
    fun submitCreate() { state.pressCreate()?.let { onCreateVault(it) } }

    fun submitRestore() { if (state.pressRestore()) onRestore() }

    @Composable override fun Content() {
        com.fairuniversal.offlineotp.ui.unlock.StartupSurfaceContent(com.fairuniversal.offlineotp.ui.unlock.StartupSurface.Setup(state, strings, chrome,
            onCreate = { password, _ -> onCreateVault(password) }, onRestore = onRestore, onFinish = onFinish))
    }
}

/** Android lifetime adapter; confirmation and password fields live in common Compose. */
class HardwareOathDeleteComposeView(activity: Activity, private val label: String,
                                    private val onConfirm: (CharArray) -> Unit,
                                    private val onDismiss: () -> Unit,
                                    private val strings: HardwareOathDialogStrings) : ComposeDialogHost(activity) {
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }
    @Composable override fun Content() {
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurfaceContent(
                com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurface.Delete(
                    inputKey = this, label = label, busy = false, onConfirm = onConfirm, onDismiss = onDismiss, strings = strings))
        }
    }
}

class HardwareOathRenameComposeView(activity: Activity, private val label: String,
                                    private val onConfirm: (CharArray, String, String) -> Unit,
                                    private val onDismiss: () -> Unit,
                                    private val strings: HardwareOathDialogStrings) : ComposeDialogHost(activity) {
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }
    @Composable override fun Content() {
        ForestTheme {
            com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurfaceContent(
                com.fairuniversal.offlineotp.ui.vault.HardwareAccountConfirmationSurface.Rename(
                    inputKey = this, label = label, busy = false, onConfirm = onConfirm, onDismiss = onDismiss, strings = strings))
        }
    }
}

/** Thin window host for a terminal pre-vault error. No credential state or native app widgets. */
class TerminalFailureComposeView(
    activity: Activity,
    private val title: String,
    private val message: String,
    private val closeLabel: String,
    private val onClose: () -> Unit
) : AbstractComposeView(activity) {
    init { setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow) }

    @Composable
    override fun Content() {
        com.fairuniversal.offlineotp.ui.unlock.SharedStartupFailureScreen(title, message, closeLabel, onClose)
    }
}


/** Credential-export value/window adapter; inherits the headless host API, not another UI body. */
class CredentialExportSelectionComposeView(
    activity: Activity,
    title: String,
    message: String,
    items: List<String>,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
    initialSelected: Set<Int> = emptySet(),
    strings: SharedProgressStrings
) : MultiChoiceSelectionComposeView(activity, title, message, items, confirmLabel, dismissLabel,
    onConfirm, onDismiss, initialSelected, strings = strings) {
    private val selection = com.fairuniversal.offlineotp.ui.vault.CredentialExportSelection(
        inputKey = this, title = title, message = message, items = items,
        confirmLabel = confirmLabel, dismissLabel = dismissLabel,
        onConfirm = onConfirm, onDismiss = onDismiss, initialSelected = initialSelected, strings = strings)
    override fun confirmSelection(selected: Set<Int>) = selection.confirm(selected)
    @Composable override fun Content() {
        ForestTheme { com.fairuniversal.offlineotp.ui.vault.CredentialExportSelectionContent(selection) }
    }
}
