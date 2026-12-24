package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.View.EntryListPresentation
import com.fairuniversal.offlineotp.ui.portable.PortableVaultCategoryIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared frame builder: what a card shows, what it hides, and which empty panel appears.
 */
class VaultProjectionTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    // EntryList assigns the stable list ids when an entry is added, so tests read them back from
    // the frame instead of inventing positions or ids of their own.
    // A row is concealed until `details_visible` says otherwise, so a fixture that asserts on a code
    // sets it; privacy tests set it back to false.
    private fun totp(issuer: String = "GitHub", label: String = "alice") =
        Entry(
            Entry.OTPType.TOTP, secret, 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1).apply { setDetailsVisible(true) }

    private fun hotp(issuer: String = "Bank", label: String = "alice") =
        Entry(
            Entry.OTPType.HOTP, secret, 1L, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1).apply { setCounter(1L); setDetailsVisible(true) }

    private fun note(label: String = "Recovery", body: String = "backup codes") =
        Entry(Entry.OTPType.NOTE, body, label, label, "").apply { setDetailsVisible(true) }

    private fun projectionOf(vararg entries: Entry): VaultProjection {
        val list = EntryList()
        for (entry in entries) list.addEntry(entry, false)
        val presentation = EntryListPresentation(list).apply { showReorderedEntries() }
        return VaultProjection(list, presentation)
    }

    /** Applies [filter] and builds its frame, as the presenter does. */
    private fun VaultProjection.refresh(filter: VaultFilter, nowMillis: Long): VaultUiState =
        applyFilter(filter).snapshot(filter, nowMillis)

    @Test
    fun aTimeEntryShowsAGroupedCodeAndItsCountdown() {
        val state = projectionOf(totp()).snapshot(VaultFilter(), nowMillis = 1_000L)
        val card = state.cards.single()
        assertEquals(VaultEntryKind.OTP, card.kind)
        assertEquals("GitHub", card.title)
        assertEquals("alice", card.label)
        assertNotNull(card.token)
        val token = requireNotNull(card.token)
        assertEquals(6, token.replace(" ", "").length)
        assertTrue("codes are grouped into halves", token.contains(" "))
        assertEquals(29, card.remainingSeconds)
        assertTrue(card.copyable)
        assertNull(card.counter)
        assertTrue("the id is the vault's stable list id", card.id > 0L)
    }

    @Test
    fun aCodeNearRolloverIsFlaggedExpiring() {
        val nearRollover = projectionOf(totp()).snapshot(VaultFilter(), nowMillis = 25_000L)
        assertTrue(nearRollover.cards.single().expiring)
        assertTrue(nearRollover.cards.single().showsExpiry)
        val early = projectionOf(totp()).snapshot(VaultFilter(), nowMillis = 2_000L)
        assertFalse(early.cards.single().expiring)
        assertFalse(early.cards.single().showsExpiry)
    }

    @Test
    fun noCountdownIsShownWhenExpiryIsDisabled() {
        val state = projectionOf(totp())
            .snapshot(VaultFilter(), nowMillis = 25_000L, appearance = VaultAppearance(expiringSeconds = 0))
        assertFalse(state.cards.single().expiring)
    }

    @Test
    fun aCounterEntryShowsItsCounterInsteadOfACountdown() {
        val card = projectionOf(hotp()).snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertEquals(1L, card.counter)
        assertNull(card.remainingSeconds)
        assertNull(card.progress)
        assertFalse(card.hasCountdown)
        assertNotNull(card.token)
    }

    @Test
    fun aMotpEntryWithoutAPinAsksForOneInsteadOfShowingAPlaceholder() {
        val motp = Entry(
            Entry.OTPType.MOTP, secret, 30, 6, "Router", "admin",
            TokenCalculator.HashAlgorithm.SHA1).apply { setDetailsVisible(true) }
        val card = projectionOf(motp).snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertTrue(card.pinRequired)
        assertNull(card.token)
        assertFalse(card.copyable)
    }

    @Test
    fun aNoteStaysPrivateUntilItIsRevealed() {
        val note = note().apply { setDetailsVisible(false) }
        val projection = projectionOf(note)
        val hidden = projection.snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertNull(hidden.revealedContent)
        assertFalse(hidden.revealed)
        assertFalse(projection.isRevealed(note.getListId()))
        assertEquals(emptyList<Long>(), projection.revealedIds())
        note.setDetailsVisible(true)
        assertTrue(projection.isRevealed(note.getListId()))
        assertEquals(listOf(note.getListId()), projection.revealedIds())
        val shown = projection.snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertTrue(shown.revealed)
        assertEquals("backup codes", shown.revealedContent)
    }

    @Test
    fun revealingOneEntryLeavesItsNeighbourPrivate() {
        val closed = note(label = "Closed").apply { setDetailsVisible(false) }
        val open = note()
        val state = projectionOf(open, closed).snapshot(VaultFilter(), nowMillis = 0L)
        assertEquals("backup codes", state.cards.single { it.id == open.getListId() }.revealedContent)
        assertNull(state.cards.single { it.id == closed.getListId() }.revealedContent)
    }

    @Test
    fun tabsCountEveryKindAndMarkTheSelection() {
        val state = projectionOf(totp(), note()).snapshot(VaultFilter(), nowMillis = 0L)
        assertEquals(EntryListPresentation.Category.entries.size, state.categories.size)
        val counts = state.categories.associate { it.category to it.count }
        assertEquals(1, counts[EntryListPresentation.Category.OTP])
        assertEquals(1, counts[EntryListPresentation.Category.NOTES])
        assertEquals(0, counts[EntryListPresentation.Category.PASSWORDS])
        assertTrue(state.categories.none { it.selected })
        val selected = projectionOf(totp(), note()).refresh(
            VaultFilter(category = EntryListPresentation.Category.NOTES), nowMillis = 0L
        )
        assertEquals(
            EntryListPresentation.Category.NOTES,
            selected.categories.single { it.selected }.category
        )
    }

    @Test
    fun anEmptyVaultExplainsHowToStart() {
        val state = projectionOf().snapshot(VaultFilter(), nowMillis = 0L)
        assertEquals(0, state.totalEntries)
        assertTrue(state.isEmpty)
        assertEquals("No entries yet", state.emptyTitle)
    }

    @Test
    fun aFilteredMissIsNotDescribedAsAnEmptyVault() {
        val query = projectionOf(totp()).refresh(VaultFilter(query = "nothing-matches"), nowMillis = 0L)
        assertEquals(0, query.cards.size)
        assertEquals("No matches", query.emptyTitle)
    }

    @Test
    fun whitespaceOnlySearchMatchesAllAndUsesTheInactiveEmptyTabState() {
        val unfiltered = projectionOf(totp()).refresh(VaultFilter(query = " \t\n"), nowMillis = 0L)
        assertEquals(1, unfiltered.cards.size)
        assertFalse(unfiltered.filter.hasQuery)

        val emptyTab = projectionOf(totp()).refresh(VaultFilter(query = " \t\n",
            category = EntryListPresentation.Category.NOTES), nowMillis = 0L)
        assertTrue(emptyTab.cards.isEmpty())
        assertFalse(emptyTab.filter.hasQuery)
        assertEquals("Nothing in this tab", emptyTab.emptyTitle)
    }

    @Test
    fun anEmptyTabIsDescribedSeparately() {
        val state = projectionOf(totp()).refresh(
            VaultFilter(category = EntryListPresentation.Category.NOTES), nowMillis = 0L
        )
        assertEquals("Nothing in this tab", state.emptyTitle)
    }

    @Test
    fun codesAndNoteBodiesNeverAppearInDiagnostics() {
        val state = projectionOf(note(), totp()).snapshot(VaultFilter(), nowMillis = 0L)
        val text = state.toString() + state.cards.joinToString(" ") { it.toString() }
        val token = state.cards.single { it.kind == VaultEntryKind.OTP }.token!!.replace(" ", "")
        assertFalse(text, text.contains(token))
        assertFalse(text, text.contains("backup codes"))
    }

    @Test
    fun searchFindsEveryMatchingEntry() {
        val state = projectionOf(
            totp(issuer = "GitHub", label = "tagged"),
            totp(issuer = "GitHub", label = "untagged")
        ).refresh(
            VaultFilter(
                query = "GitHub",
            ),
            nowMillis = 0L
        )
        assertEquals(2, state.cards.size)
    }

    @Test
    fun aBackwardsClockStillProducesACountedDownCard() {
        val state = projectionOf(totp()).snapshot(VaultFilter(), nowMillis = -1_000L)
        assertEquals(1, state.cards.single().remainingSeconds)
    }

    @Test
    fun aRevealedPasswordArchiveReportsSizeWithoutDecodingPasswordColumns() {
        val archive = com.fairuniversal.offlineotp.Database.Entry.passwordArchive(
            "vault.kdbx",
            "archive-secret-data".toByteArray()
        )
        try {
            archive.setDetailsVisible(false)
            val hidden = projectionOf(archive).snapshot(VaultFilter(), nowMillis = 0L)
            assertEquals(null, hidden.cards.single().revealedContent)
            archive.setDetailsVisible(true)
            val revealed = projectionOf(archive).snapshot(VaultFilter(), nowMillis = 0L)
            val card = revealed.cards.single()
            assertEquals(VaultEntryKind.PASSWORDS, card.kind)
            assertEquals("Password archive (19 bytes)", card.revealedContent)
        } finally {
            archive.destroy()
        }
    }

    @Test
    fun portableVaultStateAlignsEmptyMessagesFilterClearAndCategoryActionLabels() {
        val emptyOtp = com.fairuniversal.offlineotp.ui.portable.PortableVaultState(
            tabs = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 0, selected = true, categoryId = PortableVaultCategoryIds.OTP),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = false, categoryId = PortableVaultCategoryIds.PASSWORDS),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Email", 0, selected = false, categoryId = PortableVaultCategoryIds.EMAILS)
            ),
            query = "",
            cards = emptyList(),
            toast = ""
        )
        assertFalse(emptyOtp.hasActiveFilter)
        assertEquals("No entries yet", emptyOtp.emptyTitle)
        assertEquals("Add an entry and it will appear in this tab.", emptyOtp.emptyMessage)
        assertEquals("Add an entry", emptyOtp.emptyActionLabel)

        val emptyPasswordsTab = emptyOtp.copy(
            tabs = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 2, selected = false, categoryId = PortableVaultCategoryIds.OTP),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = true, categoryId = PortableVaultCategoryIds.PASSWORDS),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Email", 0, selected = false, categoryId = PortableVaultCategoryIds.EMAILS)
            )
        )
        assertFalse(emptyPasswordsTab.hasActiveFilter)
        assertEquals("Nothing in this tab", emptyPasswordsTab.emptyTitle)
        assertEquals("Entries of this kind appear here.", emptyPasswordsTab.emptyMessage)
        assertEquals("Add password", emptyPasswordsTab.emptyActionLabel)

        val emptyEmailsTab = emptyPasswordsTab.copy(
            tabs = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 2, selected = false, categoryId = PortableVaultCategoryIds.OTP),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = false, categoryId = PortableVaultCategoryIds.PASSWORDS),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Email", 0, selected = true, categoryId = PortableVaultCategoryIds.EMAILS)
            )
        )
        assertEquals("Add email account", emptyEmailsTab.emptyActionLabel)

        val searchMiss = emptyPasswordsTab.copy(query = "not found")
        assertTrue(searchMiss.hasActiveFilter)
        assertEquals("No matches", searchMiss.emptyTitle)
        assertEquals("No entry matches the current search.", searchMiss.emptyMessage)
    }

    @Test
    fun `empty tab primary action label adapts to email and password categories`() {
        val defaults = VaultStrings.English
        assertEquals("Add entry", defaults.addEntryTitle(null))
        assertEquals("Add entry", defaults.addEntryTitle(EntryListPresentation.Category.OTP))
        assertEquals("Add entry", defaults.addEntryTitle(EntryListPresentation.Category.NOTES))
        assertEquals("Add entry", defaults.addEntryTitle(EntryListPresentation.Category.SSH_KEYS))
        assertEquals("Add password", defaults.addEntryTitle(EntryListPresentation.Category.PASSWORDS))
        assertEquals("Add email account", defaults.addEntryTitle(EntryListPresentation.Category.EMAILS))

        val custom = defaults.copy(
            addEntry = "Add",
            addEmailEntry = "New email",
            addPasswordEntry = "New password"
        )
        assertEquals("Add", custom.addEntryTitle(EntryListPresentation.Category.OTP))
        assertEquals("New password", custom.addEntryTitle(EntryListPresentation.Category.PASSWORDS))
        assertEquals("New email", custom.addEntryTitle(EntryListPresentation.Category.EMAILS))
    }

    @Test
    fun aConcealedRowKeepsIdentityPlacementAndMaskAndLosesEveryValue() {
        val closed = totp().apply {
            setThumbnailName("github"); setHiddenLabel("alice@example.com"); setDetailsVisible(false)
        }
        val open = hotp()
        val state = projectionOf(closed, open).snapshot(VaultFilter(), nowMillis = 25_000L)
        val card = state.cards.single { it.id == closed.getListId() }
        assertEquals("••• •••", card.token)
        assertNull(card.previousToken)
        assertNull(card.counter)
        assertNull(card.remainingSeconds)
        assertNull(card.progress)
        assertNull(card.customPeriodSeconds)
        assertNull(card.revealedContent)
        assertNull(card.detailLabel)
        assertFalse(card.revealed)
        assertFalse(card.expiring)
        assertFalse(card.pinRequired)
        assertFalse(card.copyable)
        assertFalse(card.canCopyAccount)
        assertFalse(card.canCopyPassword)
        assertFalse(card.canEditPassword)
        // Identity and placement the list still needs.
        assertEquals("GitHub", card.title)
        assertEquals("GitHub", card.thumbnailName)
        assertEquals(VaultEntryKind.OTP, card.kind)
        assertTrue(card.canMoveDown)
        // The rule is per row: the entry beside it keeps its values.
        val shown = state.cards.single { it.id == open.getListId() }
        assertTrue(shown.revealed)
        assertTrue(shown.token!!.any { it.isDigit() })
        assertTrue(shown.copyable)
    }

    @Test
    fun aConcealedMotpRowWithoutAPinShowsNoHint() {
        val motp = Entry(Entry.OTPType.MOTP, secret, 30, 6, "Router", "admin", TokenCalculator.HashAlgorithm.SHA1)
        val card = projectionOf(motp).snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertFalse(card.pinRequired)
        assertNull(card.token)
    }

    @Test
    fun theFrameAttachesTheDetailLabelOnlyToRevealedRows() {
        val open = totp(label = "alice").apply { setHiddenLabel("alice@example.com") }
        val closed = totp(label = "bob").apply { setHiddenLabel("bob@example.com"); setDetailsVisible(false) }
        val plain = totp(label = "carol")
        val cards = projectionOf(open, closed, plain).snapshot(VaultFilter(), nowMillis = 5_000L)
            .cards.associateBy { it.id }
        assertEquals("alice@example.com", cards.getValue(open.getListId()).detailLabel)
        assertNull(cards.getValue(closed.getListId()).detailLabel)
        assertNull("a rule that yields nothing keeps null, not an empty string",
            cards.getValue(plain.getListId()).detailLabel)
    }

    @Test
    fun theDetailLabelRuleCoversHiddenLabelsAndSshSummaries() {
        val plain = totp()
        assertEquals("", VaultCards.detailLabel(plain))
        plain.setHiddenLabel("alice@example.com")
        assertEquals("alice@example.com", VaultCards.detailLabel(plain))
        val key = ManualEntryInput(
            type = Entry.OTPType.SSH_KEY, label = "Server", secret = "private key",
            publicKey = "public key",
            sshHost = "host.example.com", sshPort = "2222", sshUser = "deploy"
        ).build()
        assertTrue(VaultCards.detailLabel(key).contains("host.example.com"))
    }
}
