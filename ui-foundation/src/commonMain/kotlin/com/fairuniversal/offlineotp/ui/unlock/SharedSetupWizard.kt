package com.fairuniversal.offlineotp.ui.unlock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.theme.ForestTheme

/**
 * The first-run steps. One flow for every build.
 *
 * Two steps: the welcome text and the vault password on one page, then create-or-restore. The
 * welcome page carried a paragraph and a Next button and nothing else — a whole screen to read one
 * sentence that belongs above the only field the wizard asks for. Encryption type is not a step — a
 * new vault is always password-encrypted — and Android cloud backup is not a step either, because
 * the app does not support the service; this module cannot offer what no build can do. The wording
 * lives in [SharedSetupWizardStrings], so a host supplies a translation and never a different flow.
 */
object SharedSetupSteps {
    const val CREDENTIALS = 0
    const val COMPLETION = 1
    const val COUNT = 2
}

/** What a Next press did, so the host can tell that the step moved from that the flow finished. */
enum class SetupAdvance { BLOCKED, MOVED, FINISH }

/**
 * The wizard's own state and decisions: which step, which typed credential, why the step is
 * blocked, and whether a submission already went out.
 *
 * Everything here is shared because none of it is platform's: the steps, the gate, the one-press
 * rule and the clearing of the typed password are the same on Android, the desktop and the iPhone.
 * A host owns only what the wizard must not: storage, key derivation, the file picker, the busy and
 * completed flags, and the platform result contract.
 *
 * Credential snapshots are never saved. [clearCredentials] is what leaves them: the host calls it
 * when setup takes ownership, and [close] calls it on teardown.
 */
class SetupWizardState(
    private val validate: (password: String, confirmation: String) -> String? = DEFAULT_VALIDATE
) {
    var step by mutableStateOf(SharedSetupSteps.CREDENTIALS)
        private set
    var password by mutableStateOf("")
        private set
    var confirmation by mutableStateOf("")
        private set
    var warning by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var completed by mutableStateOf(false)
        private set
    var restoring by mutableStateOf(false)
        private set
    var notice by mutableStateOf("")
        private set
    var closed by mutableStateOf(false)
        private set

    /** Publishes provisioning state; the host calls this after every task transition. */
    fun render(busy: Boolean, completed: Boolean) {
        if (closed) return
        this.busy = busy
        this.completed = completed
    }

    /**
     * Publishes restore feedback for the completion step. A non-empty [notice] reports failure.
     *
     * [busy] follows [restoring]: `pressRestore` set it before the picker opened, and a failure that
     * left it set disabled Back, Next, Create and Restore at once — the page reported a bad backup
     * password and then could not be left without killing the app.
     */
    fun renderRestore(restoring: Boolean, notice: String) {
        if (closed) return
        this.restoring = restoring
        this.notice = notice
        this.busy = restoring
    }

    fun currentStep(): Int = step

    fun passwordSnapshot(): String = password

    fun changePassword(value: String) {
        if (closed || busy) return
        if (value.length > PortableInputBounds.MAX_TEXT_CHARS) return
        password = value
        warning = ""
    }

    fun changeConfirmation(value: String) {
        if (closed || busy) return
        if (value.length > PortableInputBounds.MAX_TEXT_CHARS) return
        confirmation = value
        warning = ""
    }

    /** Drops both credential snapshots; the host calls this once setup owns the password. */
    fun clearCredentials() {
        password = ""
        confirmation = ""
    }

    fun close() {
        closed = true
        busy = false
        restoring = false
        notice = ""
        clearCredentials()
        warning = ""
    }

    fun goBack() {
        if (closed || busy || completed || step == SharedSetupSteps.CREDENTIALS) return
        step -= 1
        warning = ""
    }

    /** Advances one step, or finishes a completed setup. A blocked step leaves a [warning]. */
    fun goNext(): SetupAdvance {
        if (closed || busy) return SetupAdvance.BLOCKED
        if (step == SharedSetupSteps.COMPLETION) return if (completed) SetupAdvance.FINISH else SetupAdvance.BLOCKED
        if (step == SharedSetupSteps.CREDENTIALS) {
            val problem = validate(password, confirmation)
            if (problem != null) {
                warning = problem
                return SetupAdvance.BLOCKED
            }
        }
        warning = ""
        step += 1
        return SetupAdvance.MOVED
    }

    /** One action per submission: a second press while busy or done dispatches nothing. */
    fun pressCreate(): String? {
        if (closed || busy || completed) return null
        busy = true
        restoring = false
        notice = ""
        return password
    }

    fun pressRestore(): Boolean {
        if (closed || busy || completed) return false
        busy = true
        restoring = true
        notice = ""
        return true
    }

    fun completionTitle(strings: SharedSetupWizardStrings): String = when {
        restoring -> strings.progressTitle
        notice.isNotEmpty() -> strings.failedTitle
        completed -> strings.doneTitle
        else -> strings.completionTitle
    }

    fun completionMessage(strings: SharedSetupWizardStrings): String = when {
        restoring -> strings.progressMessage
        notice.isNotEmpty() -> notice
        completed -> strings.doneMessage
        else -> strings.completionMessage
    }

    companion object {
        /**
         * The full credential baseline, applied when a host supplies no validator of its own. A
         * host that adds one (the Android translation) still cannot create a shorter or broken
         * vault password than this floor through the wizard.
         */
        val DEFAULT_VALIDATE: (password: String, confirmation: String) -> String? = { password, confirmation ->
            val strings = SharedSetupWizardWording.of()
            when (com.fairuniversal.offlineotp.ui.portable.SetupCredentialPolicy.problem(password, confirmation)) {
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.EMPTY -> strings.validationEmpty
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.BROKEN_CHARACTER -> strings.validationBrokenCharacter
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.TOO_SHORT -> strings.validationTooShort
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.TOO_LONG -> strings.validationTooLong
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.CONFIRMATION_EMPTY,
                com.fairuniversal.offlineotp.ui.portable.SetupCredentialProblem.MISMATCH -> strings.validationMismatch
                null -> null
            }
        }
    }
}

/**
 * The whole first-run flow as one screen tree: the shared shell, the shared step bodies, and the
 * shared [SetupWizardState] behind them.
 *
 * A host mounts this and does three things — it takes the password when the user asks to create a
 * vault, it opens its own backup picker when the user asks to restore, and it publishes busy,
 * completed, restoring and failure back into the state. Nothing here reads a resource, a file or a
 * session, which is what lets the same code run on Android, the desktop and the iPhone.
 */
@Composable
fun SharedSetupWizardScreen(
    state: SetupWizardState,
    strings: SharedSetupWizardStrings = SharedSetupWizardWording.of(),
    chrome: SharedSetupStrings = SharedSetupWording.of(),
    onCreate: (password: String, confirmation: String) -> Unit,
    onRestore: () -> Unit,
    onFinish: () -> Unit,
    credentialOptions: (@Composable () -> Unit)? = null,
    /**
     * The language choice this wizard's welcome step offers, or null when the host has no storage
     * for it. A host that can save a language supplies one here; the rows and their words are
     * shared, so what it supplies is the stored value and the sink, never a list.
     */
    language: SharedLanguageSelection? = null
) {
    // Closing is terminal: no field or action of a torn-down wizard stays on screen.
    if (state.closed) return
    // The welcome step's language row, disabled while the step is provisioning: a language switch
    // must not race the task that owns the settings the switch would be written to.
    val languageRow: (@Composable () -> Unit)? = language?.let { selection ->
        val row: @Composable () -> Unit = {
            SharedLanguageRow(SharedLanguageSelection(selection.selected, selection.onChoose,
                selection.enabled && !state.busy && !state.completed))
        }
        row
    }
    ForestTheme {
        SharedSetupShell(state.step, SharedSetupSteps.COUNT, strings.backLabel, strings.nextLabel,
            state.busy, state.completed, state::goBack, {
                if (state.goNext() == SetupAdvance.FINISH) onFinish()
            }, strings = chrome) {
            when (state.step) {
                SharedSetupSteps.COMPLETION -> SharedSetupCompletionScreen(
                    state.completionTitle(strings), state.completionMessage(strings),
                    strings.createLabel, strings.restoreLabel, state.busy, state.completed,
                    { state.pressCreate()?.let { onCreate(it, state.confirmation) } },
                    { if (state.pressRestore()) onRestore() })
                // The welcome paragraph introduces the page, and the password section keeps its own
                // heading underneath it. Password is the only credential a new vault can have, so
                // the step offers no choice rows at all: an empty list is how this screen says
                // there is no alternative.
                else -> SharedSetupCredentialsScreen(
                    strings.welcomeTitle, strings.welcomeDescription, emptyList(), -1, emptySet(),
                    true, state.password, state.confirmation,
                    strings.passwordLabel, strings.confirmationLabel, state.warning,
                    {}, state::changePassword, state::changeConfirmation, {
                        if (state.goNext() == SetupAdvance.FINISH) onFinish()
                    },
                    sectionTitle = strings.passwordTitle, sectionDescription = strings.passwordDescription,
                    passwordHint = strings.passwordHint, rootWarning = strings.rootWarning,
                    credentialOptions = credentialOptions, topSlot = languageRow)
            }
        }
    }
}
