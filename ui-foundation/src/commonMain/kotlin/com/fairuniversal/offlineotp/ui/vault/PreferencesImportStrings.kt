package com.fairuniversal.offlineotp.ui.vault

/**
 * Wording for the shared portable-preferences import confirmation.
 *
 * Three things are *not* in this value, and each is deliberate:
 *
 * * [onlyLine] and [failureLine] take the platform name as an argument. A preferences file is addressed to
 *   one client, and the host is the only thing that knows which — "Android", "iOS", "desktop";
 * * the apply detail is the host's. Android resolves it from its own translated
 *   `preferences_import_question_detail`, and iOS has its own wording because iOS carries different
 *   settings (no card layout). [applyDetail] here is only the fallback for a host that passes none;
 * * `failureText` on the dialog still wins over [failureLine], because a host that can name the problem
 *   safely says something more useful than the generic line.
 */
data class PreferencesImportStrings(
    val title: String = "Import preferences",
    val onlyLine: (String) -> String = { platform ->
        "Only $platform portable settings are imported. Vault entries, passwords and authentication " +
            "material are not changed. Settings absent from the file keep their current values."
    },
    val reading: String = "Reading preferences…",
    val readyLine: (Int, Int) -> String = { count, skipped ->
        "$count settings ready; $skipped unknown or disallowed settings skipped."
    },
    val applyDetail: String = "Apply updates the current sort, card layout and auto-lock timeout when included. A file may disable auto-lock; import only preferences you trust.",
    val failureLine: (String) -> String = { platform ->
        "Could not import preferences. Check the file's $platform format, size and storage. " +
            "Cancel to select another file."
    },
    val applyAction: String = "Apply settings",
    val cancel: String = "Cancel"
)
