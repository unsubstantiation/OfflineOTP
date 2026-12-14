package com.fairuniversal.offlineotp.domain

/** Ephemeral presentation facts. Callers must not cache secret-bearing details after conceal/lock. */
class EntryDetailLine(val label: String, val value: String) {
    override fun toString() = "EntryDetailLine(redacted)"
}
object EntryDetailsPresentation {
    fun metadata(kind: String, issuer: String, label: String, algorithm: String, digits: Int,
                 counter: Long, period: Int, publicKey: String = "", hasPrivateKey: Boolean = false,
                 sshHost: String = "", sshPort: Int = 0, sshUsername: String = ""): List<EntryDetailLine> = buildList {
        fun row(name: String, value: String) { if (value.isNotEmpty()) add(EntryDetailLine(name, value)) }
        row("Type", if (kind == "SSH_KEY") "Keys" else kind); row("Issuer", issuer); row("Account", label)
        if (kind == "SSH_KEY") {
            row("Host", sshHost); if (sshPort > 0) row("Port", sshPort.toString()); row("Username", sshUsername)
            val type = publicKey.trim().substringBefore(' ')
            if (type.startsWith("ssh-") || type.startsWith("ecdsa-") || type.startsWith("sk-")) row("Key type", type)
            row("Public key", publicKey)
            if (hasPrivateKey) row("Private key", "Stored")
        } else if (kind in setOf("TOTP", "HOTP", "STEAM", "MOTP")) {
            if (kind == "TOTP" || kind == "HOTP") row("Algorithm", algorithm)
            row("Digits", digits.toString())
            if (kind == "HOTP") row("Counter", counter.toString())
            else row("Period", "${if (kind == "MOTP") 10 else period}s")
        }
    }
    fun passwords(names: List<String>, values: List<String>): List<EntryDetailLine> {
        require(names.size == values.size)
        val columns = names.indices.associate { names[it] to values[it] }
        val session = columns["sshboss_session_json"].orEmpty()
        if (session.isEmpty()) return names.indices.filter { values[it].isNotEmpty() }.map { EntryDetailLine(names[it], values[it]) }
        return buildList {
            fun row(name: String, value: String) { if (value.isNotEmpty()) add(EntryDetailLine(name, value)) }
            row("URL", columns["url"].orEmpty()); row("Username", columns["username"].orEmpty()); row("Password", columns["password"].orEmpty())
            try {
                val site = EntryJsonText.parse(session) as EntryObject
                fun text(obj: EntryObject, key: String) = (obj[key] as? EntryText)?.value.orEmpty()
                fun port(obj: EntryObject) = (obj["port"] as? EntryNumber)?.decimal.orEmpty()
                fun host(obj: EntryObject): String {
                    val host = text(obj, "host")
                    return host + port(obj).takeIf { host.isNotEmpty() && it.isNotEmpty() && it != "0" }?.let { ":$it" }.orEmpty()
                }
                row("Protocol", text(site, "protocol")); row("Host", host(site))
                row("Remote directory", text(site, "remote_directory"))
                row("Key passphrase", text(site, "key_passphrase"))
                row("SSH key entry", columns["sshboss_ssh_key_label"].orEmpty())
                (site["tunnel"] as? EntryObject)?.let { tunnel ->
                    if ((tunnel["enabled"] as? EntryBoolean)?.value == true || text(tunnel, "host").isNotEmpty()) {
                        row("Jump host", host(tunnel)); row("Jump-host username", text(tunnel, "username"))
                        row("Jump-host password", text(tunnel, "password"))
                        row("Jump-host key passphrase", text(site, "tunnel_passphrase"))
                        row("Jump-host key entry", columns["sshboss_tunnel_key_label"].orEmpty())
                    }
                }
                val proxyHost = text(site, "proxy_host")
                if (proxyHost.isNotEmpty()) {
                    row("Proxy", proxyHost); row("Proxy method", text(site, "proxy_method"))
                    row("Proxy port", (site["proxy_port"] as? EntryNumber)?.decimal.orEmpty())
                    row("Proxy username", text(site, "proxy_username")); row("Proxy password", text(site, "proxy_password"))
                }
                (site["extra_fields"] as? EntryObject)?.let { extra ->
                    for ((key, title) in listOf("s3_access_key" to "S3 access key", "s3_secret_key" to "S3 secret key",
                        "s3_session_token" to "S3 session token", "s3_region" to "S3 region",
                        "s3_endpoint" to "S3 endpoint", "s3_bucket" to "S3 bucket")) row(title, text(extra, key))
                }
            } catch (_: Exception) { row("sshboss_session_json", session) }
            names.indices.filter { names[it] !in setOf("url", "username", "password", "sshboss_session_json", "sshboss_ssh_key_label", "sshboss_tunnel_key_label") }
                .forEach { row(names[it], values[it]) }
        }
    }
    fun format(rows: List<EntryDetailLine>): String = rows.joinToString("\n\n") { "${it.label}: ${it.value}" }
}
