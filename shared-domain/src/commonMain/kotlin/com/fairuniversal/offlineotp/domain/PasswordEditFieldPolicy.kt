package com.fairuniversal.offlineotp.domain

/** Stable browser/custom-column field semantics shared by edit seeding and record updates. */
object PasswordEditFieldPolicy {
    fun normalized(name: String): String = name.trim().lowercase()
    fun secret(name: String): Boolean = normalized(name) in setOf("password", "pass", "login_password", "passphrase", "pwd", "secret")
    fun common(name: String): Boolean = normalized(name) in setOf("url", "username", "password")
}
