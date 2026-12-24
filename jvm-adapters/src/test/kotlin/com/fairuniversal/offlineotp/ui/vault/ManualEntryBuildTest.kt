package com.fairuniversal.offlineotp.ui.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Utilities.TokenCalculator

/** What each kind reads from the manual form, how typed numbers are read, and the stamp a new entry gets. */
class ManualEntryBuildTest {

    private fun create(
        type: Entry.OTPType, secret: String, digits: String = "6", timing: String = "30",
        pin: String = "", publicKey: String = "", label: String = "label"
    ): Entry = ManualEntryInput(type = type, issuer = "issuer", label = label, secret = secret, digits = digits,
        timing = timing, pin = pin, publicKey = publicKey).build()

    @Test
    fun timeBasedDraftsKeepTheirTypedPeriodDigitsAndAlgorithm() {
        val entry = create(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", digits = "8", timing = "45")
        try {
            assertTrue(entry.isTimeBased())
            assertEquals(8, entry.getDigits())
            assertEquals(45, entry.getPeriod())
        } finally { entry.destroy() }
    }

    @Test
    fun hotpDraftUsesTheTimingFieldAsItsCounter() {
        val entry = create(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", timing = "17")
        try {
            assertTrue(entry.isCounterBased())
            assertEquals(17L, entry.getCounter())
        } finally { entry.destroy() }
    }

    @Test
    fun motpDraftKeepsTheRawSeedAndAnOptionalPin() {
        // mOTP has no digits field of its own, so an unreadable one cannot reject it.
        val entry = create(Entry.OTPType.MOTP, "0123456789abcdef", digits = "nonsense", timing = "", pin = "1234")
        try {
            assertEquals("0123456789abcdef", entry.getSecretEncoded())
            assertEquals("1234", entry.getPin())
        } finally { entry.destroy() }
    }

    @Test
    fun noteAndSshDraftsIgnoreTheDigitsAndTimingFieldsTheyCannotShow() {
        val note = create(Entry.OTPType.NOTE, "first line\nsecond line", digits = "", timing = "")
        try {
            assertEquals("first line\nsecond line", note.getNote())
            assertEquals(TokenCalculator.TOTP_DEFAULT_DIGITS, note.getDigits())
        } finally { note.destroy() }

        val ssh = create(Entry.OTPType.SSH_KEY, "private key text", digits = "nonsense",
            timing = "", publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAA test@example")
        try {
            assertEquals("ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAA test@example",
                ssh.getSshKeys().publicKey)
            assertEquals("private key text", ssh.getSshKeys().privateKey)
        } finally { ssh.destroy() }
    }

    @Test
    fun sshDraftCarriesItsConnection() {
        val ssh = ManualEntryInput(type = Entry.OTPType.SSH_KEY, label = "label", secret = "private",
            sshHost = "example.com", sshPort = "2222", sshUser = "user", sshPassword = "secret").build()
        try {
            val connection = ssh.getSshConnection()!!
            assertEquals(listOf("example.com", "2222", "user", "secret"),
                listOf(connection.host, connection.port.toString(), connection.username, connection.password))
        } finally { ssh.destroy() }
    }

    @Test
    fun aTypedDigitOrPeriodOrCounterMustBeANumber() {
        for (type in listOf(Entry.OTPType.TOTP, Entry.OTPType.HOTP)) {
            val rejected = try {
                create(type, "JBSWY3DPEHPK3PXP", digits = "six").destroy()
                false
            } catch (_: IllegalArgumentException) {
                true
            }
            assertTrue("$type accepted unparsable digits", rejected)
        }
        for (timing in listOf("", " thirty", "30s")) {
            val rejected = try {
                create(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", timing = timing).destroy()
                false
            } catch (_: IllegalArgumentException) {
                true
            }
            assertTrue("TOTP accepted period '$timing'", rejected)
        }
        val hotpRejected = try {
            create(Entry.OTPType.HOTP, "JBSWY3DPEHPK3PXP", timing = "1.5").destroy()
            false
        } catch (_: IllegalArgumentException) {
            true
        }
        assertTrue(hotpRejected)
        // Surrounding whitespace is a typing artefact, not a rejected value.
        create(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP", digits = " 6 ", timing = " 30 ").destroy()
    }

    @Test
    fun theTypesTheFormsDoNotOfferAreRefused() {
        for (type in listOf(Entry.OTPType.PASSWORD, Entry.OTPType.PASSWORD_ARCHIVE, Entry.OTPType.EMAIL)) {
            val rejected = try {
                create(type, "JBSWY3DPEHPK3PXP").destroy()
                false
            } catch (_: IllegalArgumentException) {
                true
            }
            assertTrue("$type was built by the draft builder", rejected)
        }
    }

    @Test
    fun aTitleIsRequiredWhereTheModelRequiresOne() {
        for (type in listOf(Entry.OTPType.NOTE, Entry.OTPType.SSH_KEY)) {
            val rejected = try {
                // An SSH key may take its title from the issuer, so both are blank here.
                ManualEntryInput(type = type, label = "  ", secret = "text",
                    publicKey = "ssh-ed25519 AAAAC3NzaC1lZDI1NTE5AAAA").build().destroy()
                false
            } catch (_: IllegalArgumentException) {
                true
            }
            assertTrue("$type accepted a blank title", rejected)
        }
    }

    @Test
    fun onlyTheSecretOfAnOtpEntryLosesItsWhitespace() {
        val otp = create(Entry.OTPType.TOTP, " JBSW Y3DP\nEHPK 3PXP ")
        val note = create(Entry.OTPType.NOTE, "two words ")
        val key = create(Entry.OTPType.SSH_KEY, "private key\n")
        try {
            assertEquals("JBSWY3DPEHPK3PXP", otp.getSecretEncoded())
            assertEquals("two words ", note.getNote())
            assertEquals("private key\n", key.getSshKeys().privateKey)
        } finally { otp.destroy(); note.destroy(); key.destroy() }
    }

    @Test
    fun aNewEntryIsStampedAsUsedNowAndAnEditKeepsItsStamp() {
        val before = System.currentTimeMillis()
        val fresh = create(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP")
        val note = create(Entry.OTPType.NOTE, "text")
        try {
            assertTrue(fresh.getLastUsed() >= before)
            assertTrue(note.getLastUsed() >= before)
            // A stamp is last-used only; the frequency still counts actual uses.
            assertEquals(0L, fresh.getUsedFrequency())
            fresh.setLastUsed(7L); fresh.setUsedFrequency(3L)
            val edited = ManualEntryInput.fromEntry(fresh).copy(label = "renamed").build(fresh)
            try {
                assertEquals(7L, edited.getLastUsed())
                assertEquals(3L, edited.getUsedFrequency())
            } finally { edited.destroy() }
        } finally { fresh.destroy(); note.destroy() }
    }

    @Test
    fun bothFormsOfferTheSameKinds() {
        val offered = ManualEntryInput.offerableTypes
        assertEquals(
            listOf(Entry.OTPType.TOTP, Entry.OTPType.HOTP, Entry.OTPType.MOTP, Entry.OTPType.STEAM,
                Entry.OTPType.NOTE, Entry.OTPType.SSH_KEY),
            offered.toList())
        // The kinds an import produces are not offered, and building one is refused above.
        for (kind in listOf(Entry.OTPType.PASSWORD, Entry.OTPType.PASSWORD_ARCHIVE, Entry.OTPType.EMAIL)) {
            assertTrue("$kind must not be offered by a manual-entry form", kind !in offered)
        }
    }

    @Test
    fun draftsSerializeWithoutRetiredTagMetadata() {
        val entry = create(Entry.OTPType.TOTP, "JBSWY3DPEHPK3PXP")
        try {
            assertEquals(false,entry.toJSON().has("tags"))
        } finally { entry.destroy() }
    }
}
