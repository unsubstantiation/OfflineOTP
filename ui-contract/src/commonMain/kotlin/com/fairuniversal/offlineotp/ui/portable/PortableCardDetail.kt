package com.fairuniversal.offlineotp.ui.portable

/**
 * The two lines a revealed card adds beside its title, as one rule.
 *
 * A revealed row prints an auxiliary line under its name — the entry's hidden label, or an SSH key's
 * connection — and a second line for what the entry *is*: a note body, a mail address, the public half
 * of a key, a password entry's site, an archive's size. The phone and the desktop share that rule
 * (`VaultCards.detailLabel` / `revealedContent`); the Apple host wrote it again in Swift, and four
 * things came out differently. The iPhone dropped the hidden label entirely, printed a whole public key
 * where the others print its first line, showed nothing for a password entry whose site lives in a
 * `host` or `site` column, and showed nothing for a mail account whose address is blank where the
 * others fall back to the account name.
 *
 * The arguments are plain strings so every host can call this: a host extracts the values from its own
 * entry type, this decides what the line says. Nothing secret enters it — a password entry contributes
 * its column *names*, never a value from another column.
 */
object PortableCardDetail {
    /** The hidden label, or an SSH key's connection summary; empty when the row has neither. */
    fun detailLabel(hiddenLabel: String, sshSummary: String): String = hiddenLabel.ifEmpty { sshSummary }

    /** A public key is printed as its first line: the card draws one line, and a key body would be cut. */
    fun sshContent(publicKey: String): String = publicKey.lineSequence().firstOrNull().orEmpty()

    /** The mail address, or the account name when the export has no address. */
    fun emailContent(address: String, name: String): String = address.ifBlank { name }

    /**
     * A password entry's site: the first of its usual columns that holds a value, else the entry's
     * column names — so an unrecognized export names what it holds instead of leaking a value.
     */
    fun passwordContent(url: String, host: String, site: String, columns: String): String =
        listOf(url, host, site).firstOrNull { it.isNotBlank() } ?: columns

    /** A password archive has no site; the card says what it is and how large. */
    fun archiveContent(bytes: Int): String = archiveContentWithStrings(bytes, PortableCardStrings())

    fun archiveContentWithStrings(bytes: Int, strings: PortableCardStrings): String = strings.archive(bytes)
}
