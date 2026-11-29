package com.fairuniversal.offlineotp.domain

/** Plaintext FairEmail backup interpretation. FairEmailImport owns transport selection and cleanup.
 * Keeps unknown account/identity fields and exact JSON numbers; results never expose diagnostics.
 */
class FairEmailBackupCodec {
    /** Export complete EMAIL records without round-tripping material through native JSON values.
     * Non-email records are ignored; invalid email material rejects the entire selection.
     */
    fun exportPlain(document: String): ByteArray? {
        val parsed = EntryDocumentCodec().decode(document).document ?: return null
        return try {
            val rows = parsed.entries.filter { it.parameters.kind == EntryRecordKind.EMAIL }.map { record ->
                val bytes = InterchangeEncoding.unbase32((record.field("secret") as EntryText).value)
                val material = try {
                    require(CredentialMaterialCodec().emailValid(bytes))
                    EntryJsonText.parse(bytes.decodeToString(throwOnInvalidSequence = true)) as EntryObject
                } finally { bytes.fill(0) }
                val account = (material["fairmail_account"] as EntryObject).fields.toMutableMap()
                val identities = (material["fairmail_identities"] as? EntryArray)?.values
                    ?: listOf(material["fairmail_identity"] ?: throw IllegalArgumentException())
                if ((account["name"] as? EntryText)?.value.orEmpty().isBlank()) {
                    account["name"] = (identities.first() as EntryObject)["email"] ?: throw IllegalArgumentException()
                }
                account["folders"] = EntryArray(emptyList())
                account["contacts"] = EntryArray(emptyList())
                account["identities"] = EntryArray(identities)
                EntryObject(account)
            }
            require(rows.isNotEmpty())
            val root = linkedMapOf<String, EntryValue>("version" to EntryNumber("1"), "accounts" to EntryArray(rows))
            for (key in listOf("answers", "searches", "certificates", "settings", "channels")) root[key] = EntryArray(emptyList())
            val text = EntryObject(root).json()
            require(EntryDocumentCodec.utf8Size(text) <= 8 * 1024 * 1024)
            text.encodeToByteArray()
        } catch (_: IllegalArgumentException) { null }
          catch (_: ClassCastException) { null }
        finally { parsed.destroy() }
    }

    fun importPlain(bytes: ByteArray, now: Long): EntryMutationResult {
        return try {
            require(bytes.isNotEmpty() && bytes.size <= 8 * 1024 * 1024)
            val text = try { bytes.decodeToString(throwOnInvalidSequence = true) }
                catch (_: Exception) { return EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT) }
            require('\u0000' !in text)
            val root = EntryJsonText.parse(text) as? EntryObject ?: throw IllegalArgumentException()
            val rows = (root["accounts"] as? EntryArray)?.values ?: listOf(root)
            require(rows.size in 1..EntryDocumentCodec.MAX_ENTRIES)
            var budget = 2L
            val documents = rows.map { value ->
                val account = value as? EntryObject ?: throw IllegalArgumentException()
                val identities = (account["identities"] as? EntryArray)?.values ?: throw IllegalArgumentException()
                require(identities.size in 1..128 && identities.all { it is EntryObject })
                val primary = identities.indexOfFirst { ((it as EntryObject)["primary"] as? EntryBoolean)?.value == true }.let { if (it < 0) 0 else it }
                val ordered = listOf(identities[primary]) + identities.filterIndexed { index, _ -> index != primary }
                val result = EntryDraftCodec().email(account.json(), EntryArray(ordered).json(), emptyList(), "Default", now)
                val json = result.json ?: throw IllegalArgumentException()
                budget += EntryDocumentCodec.utf8Size(json) + 1L
                require(budget <= EntryDocumentCodec.MAX_BYTES)
                json.removePrefix("[").removeSuffix("]")
            }
            val json = documents.joinToString(",", "[", "]")
            val checked = EntryDocumentCodec().decode(json).document ?: throw IllegalArgumentException()
            checked.destroy()
            EntryMutationResult(json, null)
        } catch (_: IllegalArgumentException) { EntryMutationResult(null, EntryMutationFailure.INVALID_DOCUMENT) }
    }
}
