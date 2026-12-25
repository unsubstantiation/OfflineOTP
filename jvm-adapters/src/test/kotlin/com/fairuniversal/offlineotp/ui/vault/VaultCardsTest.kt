package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One row at a time, without a projection: what a revealed row carries and what a concealed one does not. */
class VaultCardsTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    private fun totp(revealed: Boolean = true, period: Int = 30): Entry =
        Entry(
            Entry.OTPType.TOTP, secret, period, 6, "GitHub", "alice",
            TokenCalculator.HashAlgorithm.SHA1).apply {
            updateOTPAt(0L, true)
            setDetailsVisible(revealed)
        }

    private fun hotp(): Entry =
        Entry(
            Entry.OTPType.HOTP, secret, 1L, 6, "Bank", "alice",
            TokenCalculator.HashAlgorithm.SHA1).apply {
            setCounter(2L)
            updateOTPAt(0L, true)
            setDetailsVisible(true)
        }

    private fun note(revealed: Boolean = true): Entry =
        Entry(Entry.OTPType.NOTE, "backup codes", "Notes", "Recovery", "")
            .apply { setDetailsVisible(revealed) }

    @Test
    fun customPeriodIsTheRolloverIntervalNotTheRemainingTime() {
        val entry = totp(period = 45)
        val card = VaultCards.of(entry, 1_000L, appearance = VaultAppearance(showIndividualCountdowns = false))
        assertEquals(45, card.customPeriodSeconds)
        assertEquals(44, card.remainingSeconds)
        assertEquals(45, VaultCards.of(entry, 44_000L).customPeriodSeconds)
        assertEquals("45 s", VaultStrings.English.customPeriod(card.customPeriodSeconds!!))
        assertEquals("interval: 45", VaultStrings(customPeriod = { "interval: $it" }).customPeriod(45))
    }

    @Test
    fun onlyNonDefaultTimeStepsCarryAPeriodLabelIncludingMotpBeforePinEntry() {
        assertNull(VaultCards.of(totp(), 0L).customPeriodSeconds)
        assertNull(VaultCards.of(hotp(), 0L).customPeriodSeconds)
        assertNull(VaultCards.of(note(), 0L).customPeriodSeconds)
        val motp = Entry(Entry.OTPType.MOTP, "0123456789abcdef", "mOTP", "alice").apply { setDetailsVisible(true) }
        val card = VaultCards.of(motp, 0L)
        assertTrue(card.pinRequired)
        assertNull(card.remainingSeconds)
        assertEquals(10, card.customPeriodSeconds)
    }

    @Test
    fun androidGroupingAndPreviousCodePreferenceUseTheSharedFormatter() {
        val entry = totp().apply { updateOTPAt(60L, true) }
        for (size in listOf(0, 2, 3, 4, 10)) {
            val card = VaultCards.of(entry, 60_000L, appearance = VaultAppearance(tokenGroupSize = size))
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableCodeFormat.grouped(entry.getCurrentOTP()!!, size), card.token)
            assertEquals(com.fairuniversal.offlineotp.ui.portable.PortableCodeFormat.grouped(entry.getPrevOTP()!!, size), card.previousToken)
        }
        assertNull(VaultCards.of(entry, 60_000L, appearance = VaultAppearance(showPreviousToken = false)).previousToken)
        entry.setDetailsVisible(false)
        assertNull(VaultCards.of(entry, 60_000L).previousToken)
    }

    @Test
    fun hidingIssuerWithholdsTheBrandOfAConcealedRowOnly() {
        val entry = totp(revealed = false).apply { setThumbnailName("github") }
        val card = VaultCards.of(entry, 0L, appearance = VaultAppearance(showIssuer = false))
        assertEquals("", card.issuer)
        assertEquals("alice", card.title)
        assertEquals("", card.thumbnailName)
        assertEquals("GitHub", entry.getIssuer())
        entry.setDetailsVisible(true)
        val shown = VaultCards.of(entry, 0L, appearance = VaultAppearance(showIssuer = false))
        assertEquals("GitHub", shown.issuer)
        assertEquals("GitHub", shown.thumbnailName)
    }

    @Test
    fun standardCountdownCanBeHiddenWithoutLosingExpiryCalculation() {
        val card = VaultCards.of(totp(), 25_000L,
            appearance = VaultAppearance(showIndividualCountdowns = false))
        assertFalse(card.showCountdown)
        assertTrue(card.showsExpiry)
        assertEquals(5, card.remainingSeconds)
    }

    @Test
    fun customStepsKeepTheirCountdownAndAConcealedRowHasNone() {
        val entry = totp(period = 60)
        val appearance = VaultAppearance(showIndividualCountdowns = false)
        assertTrue(VaultCards.of(entry, 1_000L, appearance = appearance).showCountdown)
        entry.setDetailsVisible(false)
        val concealed = VaultCards.of(entry, 25_000L, appearance = VaultAppearance())
        assertFalse(concealed.hasCountdown)
        assertFalse(concealed.showsExpiry)
        assertNull(concealed.customPeriodSeconds)
        assertFalse(VaultCards.of(hotp(), 0L, appearance = appearance).hasCountdown)
    }

    @Test
    fun aTimeEntryCarriesTheGroupedCodeAndItsCountdown() {
        val card = VaultCards.of(totp(), nowMillis = 1_000L)
        assertEquals(VaultEntryKind.OTP, card.kind)
        assertNotNull(card.token)
        val token = requireNotNull(card.token)
        assertTrue("codes are grouped into halves", token.contains(" "))
        assertEquals(6, token.replace(" ", "").length)
        assertEquals(29, card.remainingSeconds)
        assertTrue(card.progress!! > 0.9f)
        assertFalse(card.expiring)
        assertTrue(card.copyable)
        assertNull(card.counter)
    }

    @Test
    fun theClockDecidesWhenACodeWarns() {
        assertFalse("a fresh step does not warn", VaultCards.of(totp(), nowMillis = 2_000L).expiring)
        val late = VaultCards.of(totp(), nowMillis = 25_000L)
        assertTrue("five seconds left warns", late.expiring)
        assertTrue(late.showsExpiry)
        assertEquals(5, late.remainingSeconds)
        // A host that wants a different warning window says so, rather than re-deriving the rule.
        assertFalse(VaultCards.of(totp(), nowMillis = 25_000L, appearance = VaultAppearance(expiringSeconds = 2)).expiring)
    }

    @Test
    fun revealedCopyAndPasswordEditRulesAreSharedValuesNotHostCopies() {
        // A revealed note copies its body, and an SSH row copies its key material; the host used to
        // re-derive both from a live-entry map before it could draw the same command menu.
        assertTrue(VaultCards.of(note(), 0L).copyable)
        assertTrue(VaultCards.of(Entry.sshKey("public", "private", "", "Key").apply { setDetailsVisible(true) }, 0L).copyable)
        // The structured password editor is offered only for a revealed row the shared editor
        // understands.
        val password = Entry.passwordFields("alice", "site",
            listOf("url" to "site", "username" to "alice", "password" to "secret"))
        assertFalse(VaultCards.of(password, 0L).canEditPassword)
        password.setDetailsVisible(true)
        assertTrue(VaultCards.of(password, 0L).canEditPassword)
    }

    @Test
    fun aFrameOffersMovesOnlyWhereTheSharedReorderRuleAllowsThem() {
        val list = EntryList().apply { addEntry(totp()); addEntry(hotp()) }
        val presentation = EntryListPresentation(list)
        val projection = VaultProjection(list, presentation)
        val unfiltered = projection.applyFilter(VaultFilter()).snapshot(VaultFilter(), 1_000L)
        assertFalse(unfiltered.cards.first().canMoveUp)
        assertTrue(unfiltered.cards.first().canMoveDown)
        assertTrue(unfiltered.cards.last().canMoveUp)
        assertFalse(unfiltered.cards.last().canMoveDown)
        // A search ends the manual view, so no row claims a move affordance in that frame.
        val query = VaultFilter(query = "a")
        val searched = projection.applyFilter(query).snapshot(query, 1_000L)
        assertEquals(2, searched.cards.size)
        assertTrue(searched.cards.none { it.canMoveUp || it.canMoveDown })
    }

    @Test
    fun groupingCanBeTurnedOffForTheHostsThatDoNotGroup() {
        val plain = VaultCards.of(totp(), nowMillis = 1_000L, appearance = VaultAppearance(groupTokens = false))
        val token = requireNotNull(plain.token)
        assertFalse(token.contains(" "))
        assertEquals(6, token.length)
    }

    @Test
    fun anHotpEntryHasACounterButNoCountdown() {
        val card = VaultCards.of(hotp(), nowMillis = 1_000L)
        assertEquals(2L, card.counter ?: -1L)
        assertNull("HOTP never expires on a clock", card.remainingSeconds)
        assertNull(card.progress)
        assertFalse(card.expiring)
    }

    @Test
    fun protectedContentAppearsOnlyWhenTheRowIsRevealed() {
        val hidden = VaultCards.of(note(revealed = false), nowMillis = 0L)
        assertNull(hidden.revealedContent)
        assertFalse(hidden.revealed)
        val shown = VaultCards.of(note(), nowMillis = 0L)
        assertEquals("backup codes", shown.revealedContent)
        assertTrue(shown.revealed)
        // Revealing a note never turns it into a code row.
        assertNull(shown.token)
        assertFalse(shown.hasToken)
    }

    @Test
    fun aPasswordEntryRevealsItsSiteAndNeverItsStoredColumns() {
        val entry = Entry.passwordFields(
            "Login", "Site",
            listOf(
                "url" to "https://example.com",
                "username" to "alice",
                "password" to "correct horse"
            )
        )
        entry.setDetailsVisible(true)
        val card = VaultCards.of(entry, nowMillis = 0L)
        assertEquals(VaultEntryKind.PASSWORDS, card.kind)
        assertEquals("https://example.com", card.revealedContent)
        assertNull(card.token)
        assertFalse("only a stored site is revealed", card.revealedContent!!.contains("correct horse"))
    }

    @Test
    fun cardsDoNotExposeRetiredTagMetadata() {
        val card = VaultCards.of(totp(), nowMillis = 0L)
        assertFalse(card.javaClass.declaredFields.any { it.name == "tags" })
        assertFalse(card.javaClass.methods.any { it.name == "getTags" })
    }

    @Test
    fun aCardFromThePaintPathRedactsItsSecretsInToString() {
        val card = VaultCards.of(totp(), nowMillis = 1_000L)
        val text = card.toString()
        assertFalse(text.contains(card.token!!))
        assertTrue(text.contains("redacted"))
    }

    @Test
    fun theKindComesFromTheSharedCategoryRule() {
        assertEquals(VaultEntryKind.NOTES, VaultCards.kindOf(note()))
        assertEquals(VaultEntryKind.OTP, VaultCards.kindOf(totp()))
        assertTrue(VaultCards.hasCode(totp()))
        assertFalse(VaultCards.hasCode(note()))
    }

    @Test
    fun aConcealedRowCarriesNoValueToCopyAndMasksItsCode() {
        val otp = totp().apply { setHiddenLabel("hunter2") }
        val shown = VaultCards.of(otp, 0L)
        assertTrue(shown.copyable)
        assertTrue(shown.canCopyAccount)
        assertTrue(shown.canCopyPassword)
        otp.setDetailsVisible(false)
        val concealed = VaultCards.of(otp, 0L)
        assertFalse(concealed.copyable)
        assertFalse(concealed.canCopyAccount)
        assertFalse(concealed.canCopyPassword)
        assertNull(concealed.detailLabel)
        assertTrue(concealed.hasToken)
        assertTrue(concealed.token!!.none { it.isDigit() })

        val note = VaultCards.of(note(), 0L)
        assertFalse(note.canCopyAccount)
        assertFalse(note.canCopyPassword)
    }
}
