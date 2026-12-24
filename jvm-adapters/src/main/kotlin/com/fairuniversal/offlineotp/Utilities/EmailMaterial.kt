package com.fairuniversal.offlineotp.Utilities

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** FairEmail account transport metadata. Stored as JSON inside the encrypted vault entry. */
object EmailMaterial {
    const val MAX_BYTES = com.fairuniversal.offlineotp.domain.CredentialMaterialCodec.MAX_EMAIL_BYTES
    const val MAX_CREDENTIAL_CHARS = 16 * 1024

    data class Account(val account: JSONObject, val identities: List<JSONObject>) {
        val identity: JSONObject get() = identities.first()
        val name: String get() = account.optString("name").orEmpty().ifBlank { identity.optString("email").orEmpty() }
        val address: String get() = identity.optString("email").orEmpty()
        override fun toString(): String = "EmailAccount(redacted)"
    }

    /**
     * One label/value row of an account's connection details. Both clients render these rows, so
     * the desktop dialog and the Android card cannot describe the same stored account differently.
     */
    data class Detail(val label: String, val value: String, val secret: Boolean = false)

    /** Replacement shown instead of a stored password when details are not being revealed. */
    const val SECRET_MASK = "********"

    /**
     * Read-only description of [account]: name and address, then the incoming server, then one
     * group per outgoing identity. Passwords are masked unless [revealSecrets] is true; a blank
     * password stays blank rather than showing a mask for a value that is not stored.
     */
    @JvmStatic
    fun details(account: Account, revealSecrets: Boolean): List<Detail> {
        return com.fairuniversal.offlineotp.domain.CredentialPresentationCodec()
            .emailPartsDetails(account.account.toString(), account.identities.map { it.toString() }, revealSecrets)
            .map { Detail(it.label, it.value, it.secret) }
    }

    /** Build one account from FairEmail's documented account + identity JSON fields. */
    @JvmStatic
    fun create(name: String, address: String,
               incomingHost: String, incomingPort: Int, incomingEncryption: Int, incomingProtocol: Int,
               incomingUser: String, incomingPassword: String, incomingAuth: Int,
               outgoingHost: String, outgoingPort: Int, outgoingEncryption: Int,
               outgoingUser: String, outgoingPassword: String, outgoingAuth: Int): Account {
        val draft = mapOf("name" to name, "address" to address,
            "inHost" to incomingHost, "inPort" to incomingPort.toString(), "inEnc" to incomingEncryption.toString(),
            "inProto" to incomingProtocol.toString(), "inUser" to incomingUser, "inPass" to incomingPassword,
            "inAuth" to incomingAuth.toString(), "outHost" to outgoingHost, "outPort" to outgoingPort.toString(),
            "outEnc" to outgoingEncryption.toString(), "outUser" to outgoingUser, "outPass" to outgoingPassword,
            "outAuth" to outgoingAuth.toString())
        val material = com.fairuniversal.offlineotp.domain.EmailEntryCodec()
            .manualAccount(null, draft, UUID.randomUUID().toString(), UUID.randomUUID().toString()).materialJson
            ?: throw IllegalArgumentException("Invalid email entry")
        return decode(material.toByteArray(Charsets.UTF_8))
    }

    @JvmStatic
    fun encode(account: JSONObject, identities: List<JSONObject>): ByteArray {
        require(identities.size in 1..128)
        val identityArray = JSONArray()
        identities.forEach { identityArray.put(it) }
        val envelope = JSONObject().put("fairmail_account", account).put("fairmail_identities", identityArray)
        val bytes = envelope.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "Email entry too large" }
        require(com.fairuniversal.offlineotp.domain.CredentialMaterialCodec().emailValid(bytes)) { "Invalid email entry" }
        return bytes
    }

    @JvmStatic
    fun decode(bytes: ByteArray): Account {
        require(com.fairuniversal.offlineotp.domain.CredentialMaterialCodec().emailValid(bytes)) { "Invalid email entry" }
        val json = decodeUtf8(bytes)
        InputPolicy.jsonDepth(json)
        val envelope = JSONObject(json)
        val account = envelope.getJSONObject("fairmail_account")
        val stored = envelope.getJSONArray("fairmail_identities")
        val identities = (0 until stored.length()).map { stored.getJSONObject(it) }
        require(identities.size in 1..128)
        return Account(JSONObject(account.toString()), identities.map { JSONObject(it.toString()) })
    }

    private fun decodeUtf8(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes)).toString()
    } catch (invalid: java.nio.charset.CharacterCodingException) {
        throw IllegalArgumentException("Invalid email entry text", invalid)
    }

}
