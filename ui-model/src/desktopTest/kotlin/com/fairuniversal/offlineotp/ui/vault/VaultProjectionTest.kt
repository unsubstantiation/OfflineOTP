package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryList
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.TokenCalculator
import com.fairuniversal.offlineotp.View.EntryListPresentation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The shared frame builder: what a card shows, what it hides, and which empty panel appears.
 * These assertions encode the behaviour the Android card and the Swing table already had, so the
 * Compose screen can replace both without inventing a third set of rules.
 */
class VaultProjectionTest {

    private val secret = "JBSWY3DPEHPK3PXP"

    // EntryList assigns the stable list ids when an entry is added, so tests read them back from
    // the frame instead of inventing positions or ids of their own.
    // The persisted `details_visible` flag defaults to false, and the frame now treats a false flag
    // as concealed, so a fixture that asserts on a code has to say the row is visible — exactly as a
    // real vault does after the first reveal. Privacy tests set the flag back to false explicitly.
    private fun totp(issuer: String = "GitHub", label: String = "alice", tags: List<String> = emptyList()) =
        Entry(
            Entry.OTPType.TOTP, secret, 30, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1, ArrayList(tags)
        ).apply { setDetailsVisible(true) }

    private fun hotp(issuer: String = "Bank", label: String = "alice") =
        Entry(
            Entry.OTPType.HOTP, secret, 1L, 6, issuer, label,
            TokenCalculator.HashAlgorithm.SHA1, ArrayList()
        ).apply { setCounter(1L); setDetailsVisible(true) }

    private fun note(label: String = "Recovery", body: String = "backup codes") =
        Entry(Entry.OTPType.NOTE, body, label, label, ArrayList(), "").apply { setDetailsVisible(true) }

    private fun projectionOf(vararg entries: Entry): VaultProjection {
        val list = EntryList()
        for (entry in entries) list.addEntry(entry, false)
        val presentation = EntryListPresentation(list).apply { showReorderedEntries() }
        return VaultProjection(list, presentation)
    }

    @Test
    fun aTimeEntryShowsAGroupedCodeAndItsCountdown() {
        val state = projectionOf(totp()).snapshot(VaultFilter(), nowMillis = 1_000L)
        val card = state.cards.single()
        assertEquals(VaultEntryKind.OTP, card.kind)
        assertEquals("GitHub", card.title)
        assertEquals("alice", card.subtitle)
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
            TokenCalculator.HashAlgorithm.SHA1, ArrayList()
        ).apply { setDetailsVisible(true) }
        val card = projectionOf(motp).snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertTrue(card.pinRequired)
        assertNull(card.token)
        assertFalse(card.copyable)
    }

    @Test
    fun aNoteStaysPrivateUntilItIsRevealed() {
        val hidden = projectionOf(note()).snapshot(VaultFilter(), nowMillis = 0L).cards.single()
        assertNull(hidden.revealedContent)
        assertFalse(hidden.revealed)
        val noteId = hidden.id
        val shown = projectionOf(note()).snapshot(
            VaultFilter(), nowMillis = 0L, revealedIds = setOf(noteId)
        ).cards.single()
        assertTrue(shown.revealed)
        assertEquals("backup codes", shown.revealedContent)
    }

    @Test
    fun revealingOneEntryLeavesItsNeighbourPrivate() {
        val plain = projectionOf(note(), totp()).snapshot(VaultFilter(), nowMillis = 0L)
        val noteId = plain.cards.single { it.kind == VaultEntryKind.NOTES }.id
        val state = projectionOf(note(), totp())
            .snapshot(VaultFilter(), nowMillis = 0L, revealedIds = setOf(noteId))
        assertEquals("backup codes", state.cards.single { it.kind == VaultEntryKind.NOTES }.revealedContent)
        assertNull(state.cards.single { it.kind == VaultEntryKind.OTP }.revealedContent)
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
    fun tagChipsCarryCountsAndFollowTheSelection() {
        val state = projectionOf(
            totp(tags = listOf("work", "2fa")),
            totp(issuer = "GitLab", tags = listOf("work")),
            note()
        ).refresh(VaultFilter(selectedTags = listOf("work")), nowMillis = 0L)
        val byName = state.tags.associateBy { it.name }
        assertEquals(2, byName.getValue("work").count)
        assertTrue(byName.getValue("work").selected)
        assertEquals(1, byName.getValue("2fa").count)
        assertFalse(byName.getValue("2fa").selected)
        assertEquals(1, byName.getValue("Untagged").count)
        assertFalse(byName.getValue("Untagged").selected)
    }

    @Test
    fun theUntaggedChipIsAbsentWhenEverythingIsTagged() {
        val state = projectionOf(totp(tags = listOf("work"))).snapshot(VaultFilter(), nowMillis = 0L)
        assertTrue(state.tags.none { it.name == "Untagged" })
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
        val tags = projectionOf(totp()).refresh(VaultFilter(selectedTags = listOf("missing")), nowMillis = 0L)
        assertEquals("No matches", tags.emptyTitle)
    }

    @Test
    fun anEmptyTabIsDescribedSeparately() {
        val state = projectionOf(totp()).refresh(
            VaultFilter(category = EntryListPresentation.Category.NOTES), nowMillis = 0L
        )
        assertEquals("Nothing in this tab", state.emptyTitle)
    }

    @Test
    fun sortOptionsCoverEveryModeAndMarkTheSelection() {
        val state = projectionOf(totp()).snapshot(
            VaultFilter(sortMode = Constants.SortMode.MOST_USED), nowMillis = 0L
        )
        assertEquals(Constants.SortMode.entries.size, state.sortOptions.size)
        assertEquals(Constants.SortMode.MOST_USED, state.sortOptions.single { it.selected }.mode)
    }

    @Test
    fun codesAndNoteBodiesNeverAppearInDiagnostics() {
        val plain = projectionOf(note(), totp()).snapshot(VaultFilter(), nowMillis = 0L)
        val noteId = plain.cards.single { it.kind == VaultEntryKind.NOTES }.id
        val state = projectionOf(note(), totp()).snapshot(
            VaultFilter(), nowMillis = 0L, revealedIds = setOf(noteId)
        )
        val text = state.toString() + state.cards.joinToString(" ") { it.toString() }
        val token = state.cards.single { it.kind == VaultEntryKind.OTP }.token!!.replace(" ", "")
        assertFalse(text, text.contains(token))
        assertFalse(text, text.contains("backup codes"))
    }

    @Test
    fun androidSemanticsLetASearchReplaceTheTagSelection() {
        val state = projectionOf(
            totp(issuer = "GitHub", label = "tagged", tags = listOf("work")),
            totp(issuer = "GitHub", label = "untagged")
        ).refresh(
            VaultFilter(
                query = "GitHub",
                selectedTags = listOf("work"),
                combination = VaultFilterCombination.SEARCH_OVERRIDES_TAGS
            ),
            nowMillis = 0L
        )
        assertEquals(2, state.cards.size)
    }

    @Test
    fun desktopSemanticsKeepSearchAndTagsTogether() {
        val state = projectionOf(
            totp(issuer = "GitHub", label = "tagged", tags = listOf("work")),
            totp(issuer = "GitHub", label = "untagged")
        ).refresh(
            VaultFilter(
                query = "GitHub",
                selectedTags = listOf("work"),
                combination = VaultFilterCombination.SEARCH_AND_TAGS
            ),
            nowMillis = 0L
        )
        assertEquals(1, state.cards.size)
        assertEquals("tagged", state.cards.single().subtitle)
    }

    @Test
    fun aTagFilterAloneStillNarrowsUnderDesktopSemantics() {
        val state = projectionOf(
            totp(issuer = "GitHub", label = "tagged", tags = listOf("work")),
            totp(issuer = "GitLab", label = "untagged")
        ).refresh(
            VaultFilter(
                selectedTags = listOf("work"),
                combination = VaultFilterCombination.SEARCH_AND_TAGS
            ),
            nowMillis = 0L
        )
        assertEquals(1, state.cards.size)
        assertEquals("GitHub", state.cards.single().title)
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
        ).apply { setDetailsVisible(true) }
        try {
            val hidden = projectionOf(archive).snapshot(VaultFilter(), nowMillis = 0L)
            assertEquals(null, hidden.cards.single().revealedContent)
            val revealed = projectionOf(archive).snapshot(
                VaultFilter(),
                nowMillis = 0L,
                revealedIds = setOf(archive.getListId())
            )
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
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 0, selected = true),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = false),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Emails", 0, selected = false)
            ),
            query = "",
            tags = emptyList(),
            includeUntagged = false,
            tagFunctionality = "OR",
            cards = emptyList(),
            sortLabel = "Order",
            toast = ""
        )
        assertFalse(emptyOtp.hasActiveFilter)
        assertEquals("No entries yet", emptyOtp.emptyTitle)
        assertEquals("Add an entry and it will appear in this tab.", emptyOtp.emptyMessage)
        assertEquals("Add an entry", emptyOtp.emptyActionLabel)

        val emptyPasswordsTab = emptyOtp.copy(
            tabs = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 2, selected = false),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = true),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Emails", 0, selected = false)
            )
        )
        assertFalse(emptyPasswordsTab.hasActiveFilter)
        assertEquals("Nothing in this tab", emptyPasswordsTab.emptyTitle)
        assertEquals("Entries of this kind appear here.", emptyPasswordsTab.emptyMessage)
        assertEquals("Add password", emptyPasswordsTab.emptyActionLabel)

        val emptyEmailsTab = emptyPasswordsTab.copy(
            tabs = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableChip("OTP", 2, selected = false),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Passwords", 0, selected = false),
                com.fairuniversal.offlineotp.ui.portable.PortableChip("Emails", 0, selected = true)
            )
        )
        assertEquals("Add email account", emptyEmailsTab.emptyActionLabel)

        val tagFilteredMiss = emptyPasswordsTab.copy(
            tags = listOf(com.fairuniversal.offlineotp.ui.portable.PortableChip("work", 1, selected = true))
        )
        assertTrue(tagFilteredMiss.hasTagFilter)
        assertTrue(tagFilteredMiss.hasActiveFilter)
        assertEquals("No matches", tagFilteredMiss.emptyTitle)
        assertEquals("No entry matches the current search and tag filter.", tagFilteredMiss.emptyMessage)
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
    fun aConcealedRowKeepsIdentityAndPlacementAndLosesEveryValue() {
        val tagged = totp(tags = listOf("work")).apply { setThumbnailName("github"); setDetailsVisible(false) }
        val hidden = hotp().apply { setDetailsVisible(false) }
        val state = projectionOf(tagged, hidden).snapshot(
            VaultFilter(), nowMillis = 5_000L, concealed = { !it.areDetailsVisible() }
        )
        val card = state.cards.single { it.id == tagged.getListId() }
        assertFalse(card.detailsVisible)
        assertNull(card.token)
        assertNull(card.previousToken)
        assertNull(card.counter)
        assertNull(card.remainingSeconds)
        assertNull(card.progress)
        assertNull(card.customPeriodSeconds)
        assertNull(card.revealedContent)
        assertNull(card.detailLabel)
        assertFalse(card.revealed)
        assertFalse(card.expiring)
        assertFalse(card.copyable)
        assertFalse(card.canCopyAccount)
        assertFalse(card.canCopyPassword)
        assertFalse(card.canEditPassword)
        assertEquals(emptyList<String>(), card.tags)
        assertEquals("", card.thumbnailName)
        // Identity the list still needs: the kind and the stable id.
        assertEquals(VaultEntryKind.OTP, card.kind)
        assertEquals(tagged.getListId(), card.id)
    }

    @Test
    fun aConcealedRowDoesNotBecomeVisibleJustBecauseTheHostRevealedIt() {
        val entry = totp().apply { setDetailsVisible(false) }
        val state = projectionOf(entry).snapshot(
            VaultFilter(), nowMillis = 5_000L,
            revealedIds = setOf(entry.getListId()), concealed = { !it.areDetailsVisible() }
        )
        val card = state.cards.single()
        assertFalse(card.revealed)
        assertNull(card.token)
        assertNull(card.revealedContent)
    }

    @Test
    fun aVisibleRowKeepsItsValuesWhenAnotherRowIsConcealed() {
        val open = totp().apply { setDetailsVisible(true) }
        val closed = totp(label = "bob").apply { setDetailsVisible(false) }
        val state = projectionOf(open, closed).snapshot(
            VaultFilter(), nowMillis = 5_000L,
            revealedIds = setOf(open.getListId(), closed.getListId()),
            concealed = { !it.areDetailsVisible() }
        )
        val shown = state.cards.single { it.id == open.getListId() }
        assertTrue(shown.detailsVisible)
        assertTrue(shown.revealed)
        assertNotNull(shown.token)
        assertTrue(state.cards.single { it.id == closed.getListId() }.token == null)
    }

    @Test
    fun aHiddenEntryIsMaskedWithoutAnyHostPolicy() {
        // The rule used to live only in Android's `concealed` lambda, so the desktop client rendered
        // an entry hidden on the phone in full: code, tags, artwork and copy affordances. The frame
        // now owns it, and a host policy can add to it but never turn it off.
        val hidden = totp(label = "alice").apply {
            setHiddenLabel("alice@example.com"); setDetailsVisible(false)
        }
        val hiddenState = projectionOf(hidden).snapshot(
            VaultFilter(), nowMillis = 5_000L, revealedIds = setOf(hidden.getListId())
        )
        val masked = hiddenState.cards.single()
        assertFalse(masked.detailsVisible)
        assertNull(masked.token)
        assertNull(masked.previousToken)
        assertNull(masked.detailLabel)
        assertNull(masked.revealedContent)
        assertFalse(masked.revealed)
        assertFalse(masked.copyable)
        assertFalse(masked.canCopyAccount)
        assertFalse(masked.canEditPassword)
        assertEquals(emptyList<String>(), masked.tags)
        assertEquals("", masked.thumbnailName)
        // An explicit host policy of "nothing is concealed" cannot unmask it either.
        val defeated = projectionOf(hidden).snapshot(
            VaultFilter(), nowMillis = 5_000L, revealedIds = setOf(hidden.getListId()),
            concealed = { false }
        ).cards.single()
        assertFalse(defeated.detailsVisible)
        assertNull(defeated.token)
        // A visible entry beside it is untouched, so the rule is per row.
        val open = totp(issuer = "GitLab", label = "bob")
        val both = projectionOf(hidden, open).snapshot(VaultFilter(), nowMillis = 5_000L)
        assertTrue(both.cards.single { it.id == open.getListId() }.detailsVisible)
        assertNotNull(both.cards.single { it.id == open.getListId() }.token)
    }

    @Test
    fun theFrameAttachesTheDetailLabelOnlyToRevealedRows() {
        val open = totp(label = "alice").apply {
            setHiddenLabel("alice@example.com"); setDetailsVisible(true)
        }
        val closed = totp(label = "bob").apply {
            setHiddenLabel("bob@example.com"); setDetailsVisible(false)
        }
        val state = projectionOf(open, closed).snapshot(
            VaultFilter(), nowMillis = 5_000L,
            revealedIds = setOf(open.getListId(), closed.getListId()),
            concealed = { !it.areDetailsVisible() },
            detailLabel = VaultCards::detailLabel
        )
        // A revealed row carries the shared rule's line; the host no longer copies cards to add it.
        assertEquals("alice@example.com", state.cards.single { it.id == open.getListId() }.detailLabel)
        // A concealed row keeps no auxiliary line even when it is in the revealed set.
        assertNull(state.cards.single { it.id == closed.getListId() }.detailLabel)
        // A revealed row whose rule yields nothing keeps null rather than an empty string.
        val plain = totp(label = "carol")
        val plainState = projectionOf(plain).snapshot(
            VaultFilter(), nowMillis = 5_000L, revealedIds = setOf(plain.getListId()),
            detailLabel = VaultCards::detailLabel
        )
        assertNull(plainState.cards.single().detailLabel)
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
