package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.ui.vault.VaultSessionState
import javax.crypto.SecretKey

/**
 * Desktop construction of the shared vault session owner.
 *
 * Entry ownership, session generations, key replacement, token refresh, lock zeroization and every
 * persisting mutation now live in [VaultSessionState] (`:jvm-adapters`), so the Android host reads the
 * same state machine. This class adds only the two desktop capabilities that owner asks for: the
 * JVM `SecretKey` type and the call that wipes it. It holds no state or decision of its own.
 */
class DesktopVaultState(key: SecretKey, entries: EntryList = EntryList()) :
    VaultSessionState<SecretKey>(key, { runCatching { it.destroy() } }, entries)
