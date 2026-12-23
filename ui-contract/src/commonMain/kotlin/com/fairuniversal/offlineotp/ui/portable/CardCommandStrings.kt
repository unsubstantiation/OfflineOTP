package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for a card command; a host maps each to its own catalogue. */
enum class VaultCardCommandWord(val fallback: String) {
    MOVE_UP("Move up"), MOVE_DOWN("Move down"),
    // The fallbacks are the JVM catalogue's English (`privacy_hide`/`privacy_reveal`), so a host
    // that assigns no resolver renders the same label as Android and the desktop (DV-03).
    PRIVACY_HIDE("Hide entry details"), PRIVACY_REVEAL("Reveal entry details"),
    COPY_TOKEN("Copy Token"), COPY_CONTENT("Copy"), COPY_ACCOUNT("Copy Account"), COPY_PASSWORD("Copy Password"),
    PIN("Enter PIN"), STEP("Next code"), HIDE("Hide"), REVEAL("Reveal"), EMAIL_DETAILS("Connection details"), EDIT("Edit")
}

/** Default accessibility description of a card command: its label, then the entry it acts on. */
object CardCommandStrings {
    fun description(label: String, name: String): String = "$label for $name"
}
