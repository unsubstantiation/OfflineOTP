package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.PasswordEditFieldPolicy

/** Initial editable fields and sensitive-field masking belong to presentation, not Swift/JVM
 * window adapters. Inputs are ephemeral; this owner neither persists nor logs returned maps.
 * Native adapters supply model values/identity only. Explicit manual-edit seed disclosure is
 * preserved; stored browser/email passwords and SSH private material are never preloaded here.
 */
object EditorDraftSeeds {
    fun manual(kind: String, values: Map<String, String>): Map<String, String> {
        val defaults = PortableEntryDraft(kind = kind)
        return mapOf("type" to defaults.kind, "issuer" to defaults.issuer, "label" to defaults.label,
            "hiddenLabel" to defaults.hiddenLabel, "secret" to defaults.secret, "digits" to defaults.digits,
            "period" to defaults.period, "counter" to defaults.counter, "algorithm" to defaults.algorithm,
            "pin" to defaults.pin, "thumbnail" to defaults.thumbnail, "publicKey" to defaults.publicKey,
            "privateKey" to "", "sshHost" to defaults.sshHost, "sshPort" to defaults.sshPort,
            "sshUsername" to defaults.sshUsername, "sshPassword" to "") + values.filterKeys {
                it !in setOf("privateKey", "sshPassword", "type")
            } + ("type" to kind)
    }

    fun passwordCreate(): Map<String, String> = password(PortablePasswordEditDraft())

    fun passwordSnapshot(metadata: Map<String, String>, fields: List<PortableEmailField>, commonEdit: Boolean,
                         archive: Boolean, archiveBytes: Int): Map<String, String> = password(PortablePasswordEditDraft(
        issuer = metadata["issuer"].orEmpty(), label = metadata["label"].orEmpty(), thumbnail = metadata["thumbnail"].orEmpty(),
        url = metadata["url"].orEmpty(), username = metadata["username"].orEmpty(), archiveMode = archive,
        archiveSizeBytes = archiveBytes, customColumnsMode = !archive && !commonEdit,
        extraFields = if (archive) emptyList() else fields.filterNot { commonEdit && PasswordEditFieldPolicy.common(it.name) }))

    fun password(initial: PortablePasswordEditDraft): Map<String, String> {
        val safe = initial.withoutPassword()
        return buildMap {
            putAll(mapOf("issuer" to safe.issuer, "label" to safe.label, "thumbnail" to safe.thumbnail,
                "url" to safe.url, "username" to safe.username, "password" to "", "note" to safe.note,
                "archiveMode" to safe.archiveMode.toString(), "customColumnsMode" to safe.customColumnsMode.toString(),
                "archiveSizeBytes" to safe.archiveSizeBytes.toString()))
            safe.extraFields.forEachIndexed { index, field ->
                put("pwColVal:$index", if (PasswordEditFieldPolicy.secret(field.name) || field.kind == PortableEmailField.KIND_SECRET) "" else field.value)
            }
        }
    }

    fun emailCreate(): Map<String, String> {
        val value = PortableEmailAccountDraft()
        return mapOf("name" to value.name, "address" to value.address, "inHost" to value.incomingHost,
            "inPort" to value.incomingPort, "inEnc" to value.incomingEncryption.toString(), "inProto" to value.protocol.toString(),
            "inAuth" to value.incomingAuth, "inUser" to value.incomingUser, "inPass" to "",
            "outHost" to value.outgoingHost, "outPort" to value.outgoingPort, "outEnc" to value.outgoingEncryption.toString(),
            "outAuth" to value.outgoingAuth, "outUser" to value.outgoingUser, "outPass" to "", "thumbnail" to value.thumbnail)
    }

    fun emailEdit(initial: PortableEmailEditDraft): Map<String, String> = buildMap {
        val safe = initial.withoutSecrets()
        putAll(mapOf("issuer" to safe.issuer, "label" to safe.label, "hiddenLabel" to safe.hiddenLabel, "thumbnail" to safe.thumbnail))
        safe.account.forEachIndexed { index, field -> put("acctVal:$index", field.value) }
        safe.identities.forEachIndexed { identity, fields ->
            fields.forEachIndexed { index, field -> put("idVal:$identity:$index", field.value) }
        }
    }

    fun emailPasswords(identityCount: Int): Map<String, String> = mapOf("identityCount" to identityCount.toString())

    fun emailSettings(initial: PortableEmailSettingsDraft): Map<String, String> = buildMap {
        putAll(mapOf("accountName" to initial.accountName.orEmpty(), "protocol" to initial.protocol.toString(),
            "inHost" to initial.incoming.host, "inPort" to initial.incoming.port,
            "inEnc" to initial.incoming.encryption.toString(), "inUser" to initial.incoming.username,
            "inAuth" to (initial.incoming.authentication ?: "0"), "identityCount" to initial.outgoing.size.toString(),
            "removableIndices" to initial.removableIdentities.sorted().joinToString(",")))
        initial.outgoing.forEachIndexed { index, connection ->
            put("outHost:$index", connection.host); put("outPort:$index", connection.port)
            put("outEnc:$index", connection.encryption.toString()); put("outUser:$index", connection.username)
            put("outAuth:$index", connection.authentication ?: "0")
        }
        initial.identities?.forEachIndexed { index, sender ->
            put("outName:$index", sender.name); put("outAddr:$index", sender.address)
        }
    }
}
