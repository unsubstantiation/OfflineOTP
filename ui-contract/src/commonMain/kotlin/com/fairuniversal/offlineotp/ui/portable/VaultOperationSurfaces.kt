package com.fairuniversal.offlineotp.ui.portable

/** Stateless shared operation forms. Never retains drafts; callers clear secret-bearing state on close.
 * String/Compose text copies cannot be physically zeroized. No operation is authorized by rendering.
 */
class VaultOperationSurfaces {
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
        val name = issuer.ifEmpty { label }
        return form("delete", "Delete account?", "", listOf(
            info("info", "Are you sure you want to remove the account \"$name\"? This cannot be undone.")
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
