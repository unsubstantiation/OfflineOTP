package com.fairuniversal.offlineotp.ui.portable

/** Stateless shared operation forms. Never retains drafts; callers clear secret-bearing state on close.
 * String/Compose text copies cannot be physically zeroized. No operation is authorized by rendering.
 */
class VaultOperationSurfaces {
    fun emailExport(operation: String, choices: List<PortableEmailExportChoice>, selected: String?): PortableSurfaceState {
        val fairEmail = operation == "fairEmailExportSelect"
        val selection = selected?.split(',')?.mapNotNull { it.trim().toLongOrNull() }?.toSet()
        return PortableSurfaceState(operation, if (fairEmail) "Export FairEmail backup" else "Export Thunderbird CSV",
            listOf(PortableSection(if (fairEmail) "Select the email accounts to export." else "Select the email credentials to export.",
                choices.map { choice ->
                    val label = listOf(choice.issuer, choice.label).filter { it.isNotEmpty() }.joinToString(" — ")
                    PortableRow("choice:${choice.entryIndex}", label.ifEmpty { if (fairEmail) "Email account" else "Credential" },
                        kind = "toggle", checked = selection?.contains(choice.entryIndex) ?: true)
                })), confirmLabel = "Export", dismissLabel = "Cancel",
            message = if (choices.isEmpty()) "There are no eligible credentials to export." else "")
    }

    fun emailAccount(draft: Map<String, String>, editing: Boolean, catalog: List<String>): PortableSurfaceState {
        fun row(key: String, title: String, fallback: String = "", kind: String = PortableRow.KIND_TEXT) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = kind)
        fun encryption(raw: String?) = when (raw?.toIntOrNull()) { 1 -> "STARTTLS"; 2 -> "None"; else -> "SSL" }
        val hint = if (editing) " (blank keeps stored)" else ""
        return PortableSurfaceState("emailEditor", if (editing) "Edit email account" else "Add email account", listOf(
            PortableSection("Account", listOf(row("name", "Display name"), row("address", "Email address"),
                row("tags", "Tags (comma separated)"), row("thumbnail", "Artwork"), info("thumbnailCatalog", "Catalog", catalog.joinToString(",")))),
            PortableSection("Incoming server", listOf(
                PortableRow("emailCycleProto", "Protocol", value = if (draft["inProto"] == "1") "POP3" else "IMAP", kind = "action"),
                info("inProtoNum", "Incoming protocol code", draft["inProto"] ?: "0"), row("inHost", "Server host"), row("inPort", "Port", "993"),
                PortableRow("emailCycleInEnc", "Security", value = encryption(draft["inEnc"]), kind = "action"),
                info("inEncNum", "Incoming security code", draft["inEnc"] ?: "0"), row("inAuth", "Authentication type", "1"),
                row("inUser", "User name"), row("inPass", "Password$hint", kind = "secure"))),
            PortableSection("Outgoing SMTP server", listOf(row("outHost", "Server host"), row("outPort", "Port", "465"),
                PortableRow("emailCycleOutEnc", "Security", value = encryption(draft["outEnc"]), kind = "action"),
                info("outEncNum", "Outgoing security code", draft["outEnc"] ?: "0"), row("outAuth", "Authentication type", "1"),
                row("outUser", "User name"), row("outPass", "Password$hint", kind = "secure")))
        ), confirmLabel = "Save", dismissLabel = "Cancel")
    }

    fun emailSettings(draft: Map<String, String>): PortableSurfaceState {
        val count = (draft["identityCount"]?.toIntOrNull() ?: 1).coerceIn(1, PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES)
        val added = (draft["addedCount"]?.toIntOrNull() ?: 0).coerceIn(0, PortableInputBounds.MAX_EMAIL_IDENTITIES)
        fun row(key: String, title: String, fallback: String = "", info: Boolean = false) =
            PortableRow(key, title, value = draft[key] ?: fallback, kind = if (info) PortableRow.KIND_INFO else PortableRow.KIND_TEXT)
        val rows = mutableListOf(row("accountName", "Account display name"), row("protocol", "Protocol", "0", true),
            row("inHost", "Incoming server"), row("inPort", "Incoming port"), row("inEnc", "Incoming encryption", "0", true),
            row("inUser", "Incoming username"), row("inAuth", "Incoming auth", "0"),
            info("identityCount", "Identities", count.toString()), row("removableIndices", "Removable", info = true),
            row("primaryIndex", "Primary", info = true), info("addedCount", "Added", added.toString()))
        for (i in 0 until count) rows += listOf(row("outName:$i", "Sender name"), row("outAddr:$i", "Sender email"),
            row("outHost:$i", "Outgoing server"), row("outPort:$i", "Outgoing port"),
            row("outEnc:$i", "Outgoing encryption", "0", true), row("outUser:$i", "Outgoing username"), row("outAuth:$i", "Outgoing auth", "0"))
        for (i in 0 until added) rows += listOf(row("addName:$i", "Added sender name"), row("addAddr:$i", "Added sender email"),
            row("addHost:$i", "Added outgoing server"), row("addPort:$i", "Added outgoing port", "587"),
            row("addEnc:$i", "Added outgoing encryption", "1", true), row("addUser:$i", "Added outgoing username"), row("addAuth:$i", "Added outgoing auth", "1"))
        return form("emailSettingsEdit", "Edit email settings", "", rows, "Save")
    }

    fun emailEdit(initial: PortableEmailEditDraft, draft: Map<String, String>, catalog: List<String>): PortableSurfaceState {
        val metadata = listOf("issuer" to ("Issuer" to initial.issuer), "label" to ("Account" to initial.label),
            "hiddenLabel" to ("Password" to initial.hiddenLabel), "tags" to ("Tags" to initial.tags),
            "thumbnail" to ("Artwork" to initial.thumbnail)).map { (key, field) ->
            PortableRow(key, field.first, value = draft[key] ?: field.second, kind = PortableRow.KIND_TEXT)
        } + info("thumbnailCatalog", "Catalog", catalog.joinToString(","))
        fun rows(fields: List<PortableEmailField>, rowPrefix: String, valuePrefix: String) = fields.mapIndexed { i, field ->
            PortableRow("$rowPrefix$i:${field.kind}:${field.name}", field.name,
                value = draft["$valuePrefix$i"] ?: field.value, kind = PortableRow.KIND_TEXT)
        }
        return PortableSurfaceState("emailEdit", "Edit email entry", listOf(
            PortableSection("Entry", metadata), PortableSection("Incoming account", rows(initial.account, "acct:", "acctVal:"))
        ) + initial.identities.mapIndexed { i, fields ->
            PortableSection("SMTP identity #${i + 1}", rows(fields, "id:$i:", "idVal:$i:"))
        }, confirmLabel = "Save", dismissLabel = "Cancel")
    }

    fun emailPasswords(identityCount: String): PortableSurfaceState = form(
        "emailPasswordEdit", "Change email passwords / tokens", "",
        listOf(info("identityCount", "Identities", identityCount)), "Save")

    fun linkImport(link: String, collecting: Boolean, imageReady: Boolean, imageFailed: Boolean,
                   cameraSupported: Boolean, migrationNotice: String?): PortableSurfaceState = form(
        "uriImport", "Import otpauth:// link", "One link or QR payload", listOf(
            PortableRow("uri", "Link", value = link, kind = PortableRow.KIND_TEXT),
            info("collecting", "Collecting", collecting.toString()),
            info("imageReady", "Image ready", imageReady.toString()),
            info("imageFailed", "Image failed", imageFailed.toString()),
            info("cameraSupported", "Camera", cameraSupported.toString())
        ) + if (migrationNotice == null) emptyList() else listOf(info("migrationNotice", "Migration", migrationNotice)), "Import")

    fun artwork(selected: String, defaultName: String, catalog: List<String>): PortableSurfaceState =
        PortableSurfaceState("thumbnailEdit", "Choose artwork", listOf(PortableSection("", listOf(
            info("selected", "Selected", selected), info("unchangedLabel", "Reset", "Reset to $defaultName"),
            info("catalog", "Catalog", catalog.joinToString(","))
        ))), dismissLabel = "Close", showConfirm = false)

    fun thunderbirdImport(previewCount: String?): PortableSurfaceState {
        val count = previewCount?.toIntOrNull() ?: 0
        val noun = if (count == 1) "credential" else "credentials"
        return form("thunderbirdConfirm", "Import Thunderbird CSV", "", listOf(
            info("info", "Import $count email $noun from this Thunderbird CSV? Identical entries will be skipped.")
        ), "Import")
    }

    fun storage(directory: String, vaultFile: String, backupFile: String, preferencesFile: String): PortableSurfaceState =
        PortableSurfaceState("storageLocation", "Storage location", listOf(PortableSection("", listOf(
            info("directory", "Directory", directory), info("file:vault", vaultFile),
            info("file:backup", backupFile), info("file:preferences", preferencesFile)
        ))), confirmLabel = "Done", dismissLabel = "Close", showConfirm = false)

    /** Null means no current entry; rendering never authorizes deletion or invents an identity. */
    fun deleteEntry(issuer: String?, label: String): PortableSurfaceState {
        if (issuer == null) return PortableSurfaceState("delete", "Delete", emptyList(), confirmLabel = "Delete")
        // The label names the entry; a blank label falls back to the issuer. This surface named the
        // issuer first, so the same entry was removed as "GitHub" here and as "alice" in the phone's
        // own prompt — `Entry.privacyTitle` has always preferred the label. The expression is spelled
        // rather than called because `:ui-contract` declares no dependencies and so cannot import the
        // entry module; a guard pins the two spellings. iOS renders this surface, so it needs none of
        // its own: the `VaultStore.displayName` copy it used to carry named no prompt at all. The
        // sentence itself is `VaultDeletePrompt.question`, which the desktop's dialog also asks.
        val name = label.ifBlank { issuer }
        return form("delete", "Delete account?", "", listOf(
            info("info", VaultDeletePrompt.question(name))
        ), "Delete")
    }

    private fun info(key: String, title: String, value: String = "") =
        PortableRow(key, title, value = value, kind = PortableRow.KIND_INFO)

    fun passwordCreate(draft: Map<String, String>, catalog: List<String>): PortableSurfaceState =
        PortableSurfaceState("passwordCreate", "Add password", listOf(PortableSection("Website login", listOf(
            PortableRow("issuer", "Title / Issuer", value = draft["issuer"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("url", "URL", value = draft["url"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("username", "Username", value = draft["username"].orEmpty(), kind = PortableRow.KIND_TEXT),
            secret("password", "Password", draft),
            PortableRow("note", "Note", value = draft["note"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("tags", "Tags", value = draft["tags"].orEmpty(), kind = PortableRow.KIND_TEXT),
            PortableRow("thumbnail", "Artwork", value = draft["thumbnail"].orEmpty(), kind = PortableRow.KIND_TEXT),
            info("thumbnailCatalog", "Catalog", catalog.joinToString(","))
        ))), confirmLabel = "Add")

    fun passwordChange(draft: Map<String, String>): PortableSurfaceState = form(
        "passwordChange", "Change vault password", "The new password is never used as a backup password",
        listOf(secret("current", "Current password", draft), secret("next", "New password", draft),
            secret("confirmation", "Confirm new password", draft)), "Change")

    fun biometricEnable(draft: Map<String, String>): PortableSurfaceState = form(
        "biometricEnable", "Enable quick unlock", "Enter the vault password to turn this on.",
        listOf(secret("password", "Vault password", draft)), "Enable")

    fun restore(draft: Map<String, String>): PortableSurfaceState = form(
        "restore", "Restore encrypted backup", "Use the export password, or the vault recovery password for a full vault file copy",
        listOf(secret("password", "Backup password", draft)) + preview(draft, "Entries"), "Restore")

    fun fairEmailImport(draft: Map<String, String>): PortableSurfaceState = form(
        "fairEmailImport", "Import FairEmail backup", "",
        listOf(secret("password", "Backup password (optional)", draft)) + preview(draft, "Accounts"), "Import")

    fun pin(entryIndex: Long, draft: Map<String, String>): PortableSurfaceState = form(
        "pinEdit", "Enter mOTP PIN", "", listOf(
            PortableRow("entryId", "Entry", value = entryIndex.toString(), kind = PortableRow.KIND_INFO),
            secret("pin", "PIN", draft)))

    fun counter(draft: Map<String, String>): PortableSurfaceState = form(
        "counterEdit", "Set HOTP counter", "", listOf(
            PortableRow("counter", "Counter", value = draft["counter"] ?: "0", kind = PortableRow.KIND_TEXT)))

    fun backupExport(draft: Map<String, String>): PortableSurfaceState = form(
        "backupExportDialog", "Back up or export vault",
        "Full file copy uses your vault recovery password. It copies the saved encrypted vault unchanged, not device preferences or local unlock records. Separate exports below can use another password.",
        listOf(
            PortableRow("vaultSnapshot", "Save full vault file copy"),
            secret("migrationPassword", "Current vault recovery password (migration only)", draft),
            PortableRow("migrateVaultSnapshot", "Migrate legacy vault and save full copy"),
            PortableRow("migrationInfo", "Migration keeps the password and entries, preserves original encrypted bytes in the local rollback file, then upgrades the saved file. Ordinary open/save never migrates.", kind = PortableRow.KIND_INFO),
            secret("backupPassword", "Backup password", draft), secret("backupConfirm", "Confirm backup password", draft)
        ), "Export")

    /** Count entry membership, not repeated occurrences inside an entry; deterministic shared order. */
    fun tags(entryTags: List<List<String>>, draft: Map<String, String>): PortableSurfaceState {
        val selected = draft["tags"].orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        val counts = mutableMapOf<String, Int>()
        entryTags.forEach { tags -> tags.distinct().forEach { tag -> counts[tag] = (counts[tag] ?: 0) + 1 } }
        return form("tagEdit", "Tags", "", listOf(
            PortableRow("tags", "Tags (comma separated)", value = draft["tags"].orEmpty(), kind = PortableRow.KIND_TEXT)
        ) + counts.keys.sorted().map { tag ->
            PortableRow("tag:$tag", tag, value = counts.getValue(tag).toString(), kind = PortableRow.KIND_TOGGLE, checked = tag in selected)
        })
    }

    private fun secret(key: String, title: String, draft: Map<String, String>) =
        PortableRow(key, title, value = draft[key].orEmpty(), kind = PortableRow.KIND_SECURE)

    private fun preview(draft: Map<String, String>, title: String): List<PortableRow> =
        draft["previewCount"]?.let { listOf(PortableRow("previewCount", title, value = it, kind = PortableRow.KIND_INFO)) }.orEmpty()

    private fun form(key: String, title: String, section: String, rows: List<PortableRow>, confirm: String = "Save") =
        PortableSurfaceState(key, title, listOf(PortableSection(section, rows)), confirmLabel = confirm)
}
