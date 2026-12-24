package com.fairuniversal.offlineotp.domain

/**
 * Writes one entry from typed values, for a form, an import and a saved vault alike.
 *
 * The field order and the values left out are part of the stored format, which the golden fixtures
 * pin: a default Steam period, an empty PIN or hidden label, a concealed entry and unset SSH fields
 * are not written.
 */
object EntryRecordWriter {
    fun write(parameters: EntryParameters, metadata: EntryMetadata, payload: ByteArray, thumbnail: String,
              pin: String, ssh: SshDestination?, extensions: Map<String, String>): String {
        val fields = fields(parameters, metadata, payload, thumbnail, pin, ssh)
        for (name in extensions.keys.sorted()) if (name !in fields) fields[name] = EntryJsonText.parse(extensions.getValue(name))
        return EntryObject(fields).json()
    }

    internal fun fields(parameters: EntryParameters, metadata: EntryMetadata, payload: ByteArray,
                        thumbnail: String, pin: String, ssh: SshDestination?): MutableMap<String, EntryValue> {
        require(metadata.validationError() == null)
        val fields = linkedMapOf<String, EntryValue>()
        fun text(name: String, value: String) { fields[name] = EntryText(value) }
        fun number(name: String, value: Long) { fields[name] = EntryNumber(value.toString()) }
        text("secret", InterchangeEncoding.base32(payload))
        text("issuer", metadata.issuer); text("label", metadata.label)
        number("digits", parameters.digits.toLong())
        text("type", parameters.kind.name); text("algorithm", parameters.algorithm.name)
        text("thumbnail", thumbnail)
        number("last_used", metadata.lastUsed); number("used_frequency", metadata.usedFrequency)
        when (parameters.kind) {
            EntryRecordKind.TOTP -> number("period", parameters.period.toLong())
            EntryRecordKind.STEAM -> if (parameters.period != OtpTiming.PERIOD_SECONDS) number("period", parameters.period.toLong())
            EntryRecordKind.HOTP -> number("counter", parameters.counter)
            EntryRecordKind.MOTP -> if (pin.isNotEmpty()) text("pin", pin)
            else -> Unit
        }
        if (metadata.hiddenLabel.isNotEmpty()) text("hidden_label", metadata.hiddenLabel)
        if (metadata.detailsVisible) fields["details_visible"] = EntryBoolean(true)
        if (parameters.kind == EntryRecordKind.SSH_KEY && ssh != null) {
            if (ssh.host.isNotEmpty()) text("ssh_host", ssh.host)
            if (ssh.port != 0) number("ssh_port", ssh.port.toLong())
            if (ssh.username.isNotEmpty()) text("ssh_username", ssh.username)
            if (ssh.password.isNotEmpty()) text("ssh_password", ssh.password)
        }
        return fields
    }
}
