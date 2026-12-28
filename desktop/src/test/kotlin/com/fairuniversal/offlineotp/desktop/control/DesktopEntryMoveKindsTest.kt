package com.fairuniversal.offlineotp.desktop.control

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.VaultJson
import com.fairuniversal.offlineotp.desktop.storage.DesktopStorage
import com.fairuniversal.offlineotp.domain.EntryModelCodec
import com.fairuniversal.offlineotp.ui.vault.ManualEntryInput
import com.fairuniversal.offlineotp.ui.vault.PasswordEntryInput
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The move against every entry kind the vault stores, since one persisting mutation writes the whole
 * documented list: a kind whose record does not survive the document it is written from would make
 * every move in that vault fail, whatever the tab.
 */
class DesktopEntryMoveKindsTest {
    private fun entry(label: String, thumb: String? = null) =
        ManualEntryInput(label = label, secret = "JBSWY3DPEHPK3PXP", thumbnailName = thumb).build()

    private fun ssh(label: String) = ManualEntryInput(
        type = Entry.OTPType.SSH_KEY, label = label, issuer = "host",
        publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAAIExample person@example.org",
        secret = "-----BEGIN OPENSSH PRIVATE KEY-----\nbody\n-----END OPENSSH PRIVATE KEY-----",
        sshHost = "example.org", sshPort = "22", sshUser = "person", sshPassword = "secret").build()

    private fun motp(label: String) = ManualEntryInput(
        type = Entry.OTPType.MOTP, label = label, issuer = "Bank", secret = "0123456789abcdef", pin = "1234").build()

    private fun hotp(label: String) = ManualEntryInput(
        type = Entry.OTPType.HOTP, label = label, issuer = "Corp", secret = "JBSWY3DPEHPK3PXP",
        digits = "6", timing = "0").build()

    private fun note(label: String) = ManualEntryInput(
        type = Entry.OTPType.NOTE, label = label, secret = "note body text").build()

    private fun password(label: String) = PasswordEntryInput(
        url = "https://example.org", username = "person", password = "pw", issuer = label,
        label = label, thumbnail = "Google").buildNew()

    private fun rounds(entries: List<Entry>): List<Boolean> {
        val codec = EntryModelCodec()
        val document = VaultJson.entriesToString(ArrayList(entries))
        val proposed = codec.decode(document).models?.map { it.recordJson }
        val persisted = codec.decode(VaultJson.entriesToString(VaultJson.stringToEntries(document)))?.models?.map { it.recordJson }
        return listOf(proposed != null, proposed == persisted)
    }

    @Test fun everyEntryKindSurvivesTheDocumentRoundTrip() {
        val email = sampleEmail()
        for ((kind, entry) in listOf(
            "totp" to entry("totp"), "totp-thumbed" to entry("thumbed", "Google"),
            "note" to note("note"), "ssh" to ssh("ssh"), "motp" to motp("motp"),
            "hotp" to hotp("hotp"), "password" to password("password"), "email" to email
        )) {
            val (decoded, stable) = rounds(listOf(entry))
            assertTrue("$kind did not decode", decoded)
            assertTrue("$kind did not round-trip", stable)
        }
    }

    @Test fun movingEachEntryKindPersists() {
        val dir = Files.createTempDirectory("move-kinds-").toFile()
        val controller = VaultController(DesktopStorage.open(dir))
        val loaded = controller.createVault("test-password") as VaultController.Session.Loaded
        val state = DesktopVaultState(loaded.key)
        try {
            val editor = EntryEditor(controller, state)
            val entries = listOf(entry("a"), note("n"), sampleEmail(), ssh("s"), password("p"), motp("m"), hotp("h"))
            entries.forEach { assertTrue("could not add ${it.getLabel()}", state.addSaved(controller, it)) }
            state.ui().reapply()
            val mover = DesktopEntryMove(state, editor::move)
            var cardIndex = 0
            while (cardIndex < state.entries().size - 1) {
                val frame = state.host(com.fairuniversal.offlineotp.ui.vault.VaultFilter()).frame(0L)
                val bound = mover.bind(frame.cards)
                assertTrue("move of row $cardIndex failed", mover.move(bound, frame.cards[cardIndex], 1))
                cardIndex++
            }
            // The order survives a reopen: a move that only reordered memory would be lost here.
            val reopened = controller.openVault("test-password") as VaultController.Session.Loaded
            val check = DesktopVaultState(reopened.key)
            check.load(reopened.entries)
            try {
                assertEquals(state.entries().map { it.getLabel() }, check.entries().map { it.getLabel() })
            } finally { check.lock() }
        } finally {
            state.lock()
            dir.deleteRecursively()
        }
    }

}
