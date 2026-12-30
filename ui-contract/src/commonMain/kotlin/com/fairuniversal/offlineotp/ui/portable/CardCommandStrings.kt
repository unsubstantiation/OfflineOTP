package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for a card command; a host maps each to its own catalogue. */
enum class VaultCardCommandWord(val fallback: String) {
    MOVE_UP("Move up"), MOVE_DOWN("Move down"),
    COPY_TOKEN("Token"), COPY_CONTENT("Copy"), COPY_ACCOUNT("Account"), COPY_PASSWORD("Password"),
    PIN("Enter PIN"), STEP("Next code"), HIDE("Hide"), REVEAL("Reveal"), EMAIL_DETAILS("Connection details"), EDIT("Edit")
}

/** Default accessibility description of a card command: its label, then the entry it acts on. */
object CardCommandStrings {
    fun description(label: String, name: String): String = "$label for $name"
}
