package com.fairuniversal.offlineotp.domain

/** Plaintext FairEmail backup interpretation. Native ports temporarily decrypt/inflate first.
 * Keeps unknown account/identity fields and exact JSON numbers; results never expose diagnostics.
 */
class FairEmailBackupCodec {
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
