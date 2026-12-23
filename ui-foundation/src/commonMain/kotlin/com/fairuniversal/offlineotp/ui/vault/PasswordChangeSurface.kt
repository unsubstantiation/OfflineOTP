package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable

/** Engine phases are adapted without letting a native host choose form/result presentation. */
enum class PasswordChangePhase { INPUT, INVALID_INPUT, WORKING, CHANGED, FAILED }

/** Ephemeral requests; credentials remain in the common form, never in request diagnostics. */
sealed interface PasswordChangeSurface {
    class Form(
        val inputKey: Any,
        val busy: Boolean,
        val result: String?,
        val invalid: Boolean,
        val onSubmit: (String, String, String) -> Unit,
        val onDismiss: () -> Unit,
        val maxFieldChars: Int,
        val requiresUnlock: Boolean = true,
        val errorText: String? = null,
        val strings: PasswordChangeStrings = PasswordChangeWording.of()
    ) : PasswordChangeSurface {
        fun submit(current: String, next: String, confirmation: String) {
            if (PasswordChangeAdmission.canSubmit(busy, result, current, next, confirmation, maxFieldChars))
                onSubmit(current, next, confirmation)
        }
        fun dismiss() { if (!busy) onDismiss() }
    }

    class Workflow(
        val inputKey: Any,
        val phase: PasswordChangePhase,
        val onSubmit: (String, String, String) -> Unit,
        val onDismiss: () -> Unit,
        val maxFieldChars: Int,
        val strings: PasswordChangeStrings = PasswordChangeWording.of(),
        val outcomes: PasswordChangeOutcomeStrings = PasswordChangeOutcomeStrings()
    ) : PasswordChangeSurface {
        fun form(): Form = Form(
            inputKey = inputKey, busy = phase == PasswordChangePhase.WORKING,
            result = when (phase) {
                PasswordChangePhase.CHANGED -> outcomes.changed
                PasswordChangePhase.FAILED -> outcomes.failed
                else -> null
            }, invalid = phase == PasswordChangePhase.INVALID_INPUT,
            onSubmit = onSubmit, onDismiss = onDismiss, maxFieldChars = maxFieldChars, strings = strings
        )
    }
}

/** Presentation readiness, not the engine's password policy or permission to rekey a session. */
object PasswordChangeAdmission {
    fun canSubmit(busy: Boolean, result: String?, current: String, next: String,
                  confirmation: String, maxFieldChars: Int): Boolean =
        !busy && result == null && current.length <= maxFieldChars && next.length <= maxFieldChars &&
            com.fairuniversal.offlineotp.ui.portable.PortableRekeyInput.validationError(current, next, confirmation) == null
}

@Composable
fun PasswordChangeSurfaceContent(surface: PasswordChangeSurface) {
    val form = when (surface) {
        is PasswordChangeSurface.Form -> surface
        is PasswordChangeSurface.Workflow -> surface.form()
    }
    PasswordChangeDialog(
        inputKey = form.inputKey, busy = form.busy, result = form.result, invalid = form.invalid,
        onSubmit = form::submit, onDismiss = form::dismiss, maxFieldChars = form.maxFieldChars,
        requiresUnlock = form.requiresUnlock, errorText = form.errorText, strings = form.strings
    )
}
