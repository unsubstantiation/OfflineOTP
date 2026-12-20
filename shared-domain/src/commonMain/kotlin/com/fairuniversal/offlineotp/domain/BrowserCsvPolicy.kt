package com.fairuniversal.offlineotp.domain

class BrowserCsvGroup internal constructor(val dialect: String, val indices: List<Int>)
class BrowserCsvGroups internal constructor(val groups: List<BrowserCsvGroup>, val foreignPasswords: Int, val archives: Int)

/** Lossless browser dialect admission; foreign credential columns are not flattened into CSV. */
class BrowserCsvPolicy {
    fun dialect(columns: List<String>): String? {
        val names = columns.map { it.trim().lowercase() }
        if (names.any { it.isEmpty() } || names.toSet().size != names.size || !names.containsAll(listOf("url", "username", "password"))) return null
        return when {
            "title" in names -> "SAFARI"
            "name" in names -> "CHROME"
            names.any { it in listOf("httprealm", "formactionorigin", "guid") } -> "FIREFOX"
            else -> null
        }
    }
    fun commonEdit(columns: List<String>): Boolean {
        val names = columns.map { it.trim().lowercase() }
        return listOf("url", "username", "password").all { key -> names.count { it == key } == 1 } &&
            names.none { it in listOf("origin", "login_uri", "hostname", "host", "user", "login_username", "pass", "login_password") }
    }
    /** Plan canonical CSV groups without passing credential values across the host boundary. */
    fun canonicalGroups(classifications: List<String>): BrowserCsvGroups {
        val buckets = linkedMapOf<String, MutableList<Int>>("CHROME" to mutableListOf(), "FIREFOX" to mutableListOf(), "SAFARI" to mutableListOf())
        var foreign = 0
        var archives = 0
        classifications.forEachIndexed { index, classification ->
            when (classification) {
                "ARCHIVE" -> archives++
                "FOREIGN" -> foreign++
                else -> buckets[classification]?.add(index)
            }
        }
        return BrowserCsvGroups(buckets.mapNotNull { (dialect, indices) ->
            if (indices.isEmpty()) null else BrowserCsvGroup(dialect, indices.toList())
        }, foreign, archives)
    }

    fun header(dialect: String): List<String> = when (dialect) {
        "CHROME" -> listOf("name", "url", "username", "password", "note")
        "FIREFOX" -> listOf("url", "username", "password", "httpRealm", "formActionOrigin", "guid", "timeCreated", "timeLastUsed", "timePasswordChanged")
        "SAFARI" -> listOf("Title", "URL", "Username", "Password", "Notes", "OTPAuth")
        else -> emptyList()
    }
}
