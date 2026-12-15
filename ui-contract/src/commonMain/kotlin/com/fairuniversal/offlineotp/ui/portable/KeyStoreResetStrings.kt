package com.fairuniversal.offlineotp.ui.portable

/** Wording identities for [KeyStoreResetFlow]; a host maps each to its own catalogue. */
enum class KeyStoreResetText(val fallback: String) {
    TITLE("Clear the KeyStore?"),
    PASSWORD_WARNING("Clearing the KeyStore can fix some problems. With Password encryption you should not lose data, but keep a backup. Clear the KeyStore?"),
    DEVICE_WARNING("Clearing the KeyStore can fix some problems. With Android KeyStore encryption you will lose all accounts. Keep a backup. Clear the KeyStore?"),
    CONFIRM("OK"), CANCEL("Cancel"),
    UNAVAILABLE("Settings changed or are unavailable. Close this confirmation and try again.")
}
