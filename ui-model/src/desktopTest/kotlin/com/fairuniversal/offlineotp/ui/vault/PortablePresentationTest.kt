package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.Utilities.BrowserPasswordCsv
import com.fairuniversal.offlineotp.Utilities.Constants
import com.fairuniversal.offlineotp.Utilities.EmailMaterial
import com.fairuniversal.offlineotp.Utilities.InputPolicy
import com.fairuniversal.offlineotp.Utilities.PasswordImport
import com.fairuniversal.offlineotp.ui.portable.PortableCard
import com.fairuniversal.offlineotp.ui.portable.PortableCardLayout
import com.fairuniversal.offlineotp.ui.portable.PortableChip
import com.fairuniversal.offlineotp.ui.portable.PortableVaultCategoryIds
import com.fairuniversal.offlineotp.ui.portable.PortableLabelDisplay
import com.fairuniversal.offlineotp.ui.portable.PortableTapMode
import com.fairuniversal.offlineotp.ui.portable.PortableDetailRow
import com.fairuniversal.offlineotp.ui.portable.PortableEmailAccountDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailConnectionDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailEditDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailField
import com.fairuniversal.offlineotp.ui.portable.PortableEmailIdentityDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailPasswordDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEmailSettingsDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDraft
import com.fairuniversal.offlineotp.ui.portable.PortableEntryDragBounds
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.portable.portableEntryDragDirection
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordEditDraft
import com.fairuniversal.offlineotp.ui.portable.PortablePasswordImportMode
import com.fairuniversal.offlineotp.ui.portable.PortableRow
import com.fairuniversal.offlineotp.ui.portable.PortableSection
import com.fairuniversal.offlineotp.ui.portable.PortableSurfaceState
import com.fairuniversal.offlineotp.ui.portable.PortableVaultState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The toolkit-free values crossing into Kotlin/Native must carry the privacy rules with them. */
class PortablePresentationTest {

    private fun card(revealed: Boolean, code: String = "123456") = PortableCard(
        index = 7,
        title = "Issuer",
        subtitle = "label",
        concealedTitle = "label",
        code = code,
        previousCode = "654321",
        metadata = "TOTP · 12s",
        secondsLeft = 12,
        revealed = revealed,
        canStep = false,
        hasCode = true,
        mark = "Issuer")

    @Test
    fun aConcealedCardCarriesNoDisplayableCode() {
        val concealed = card(revealed = false)
        assertEquals("", concealed.visibleCode())
        assertEquals("label", concealed.visibleTitle(hideIssuer = true))
        assertEquals("Issuer", concealed.visibleTitle(hideIssuer = false))

        val revealed = card(revealed = true)
        assertEquals("123456", revealed.visibleCode())
        assertEquals("Issuer", revealed.visibleTitle(hideIssuer = true))
        assertFalse(revealed.toString().contains("123456"))
        assertFalse(revealed.toString().contains("654321"))
    }

    @Test
    fun expiryWarningAndPinPromptFollowCardFlags() {
        assertFalse(card(revealed = true).isExpiring)
        assertTrue(card(revealed = true).copy(secondsLeft = 5).isExpiring)
        assertFalse(card(revealed = true).copy(secondsLeft = 0).isExpiring)
        assertFalse(card(revealed = true).copy(hasCode = false, secondsLeft = 3).isExpiring)
        val motpNoPin = card(revealed = true).copy(hasCode = false, pinRequired = true)
        assertTrue(motpNoPin.pinRequired)
        assertEquals(InputPolicy.MAX_TEXT_CHARS, PortableInputBounds.MAX_TEXT_CHARS)
        assertEquals(InputPolicy.MAX_URI_CHARS, PortableInputBounds.MAX_URI_CHARS)
        assertEquals(InputPolicy.MAX_SHORT_TEXT_CHARS, PortableInputBounds.MAX_SHORT_TEXT_CHARS)

        assertEquals(InputPolicy.MAX_NOTE_CHARACTERS, PortableInputBounds.MAX_NOTE_CHARACTERS)
        assertEquals(BrowserPasswordCsv.MAX_FIELD_CHARS, PortableInputBounds.MAX_PASSWORD_FIELD_CHARS)
        assertEquals(EmailMaterial.MAX_CREDENTIAL_CHARS, PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS)
        assertFalse(PortableDetailRow("Password", "top-secret").toString().contains("top-secret"))
        assertFalse(PortablePasswordEditDraft(password = "top-secret").toString().contains("top-secret"))
        assertFalse(PortableEmailAccountDraft(incomingPassword = "top-secret").toString().contains("top-secret"))
        assertFalse(PortableEntryDraft(secret = "JBSWY3DPEHPK3PXP").toString().contains("JBSWY3DPEHPK3PXP"))
        val scrubbed = PortableEntryDraft(
            secret = "JBSWY3DPEHPK3PXP",
            algorithm = "SHA512",
            pin = "1234",
            hiddenLabel = "vault-hint",
            privateKey = "ssh-key",
            sshPassword = "pw",
            clearHiddenLabel = true
        ).withoutSecrets()
        assertEquals("", scrubbed.secret)
        assertEquals("", scrubbed.pin)
        assertEquals("", scrubbed.hiddenLabel)
        assertEquals("", scrubbed.privateKey)
        assertEquals("", scrubbed.sshPassword)
        assertEquals("SHA512", scrubbed.algorithm)
        assertTrue(scrubbed.clearHiddenLabel)
        assertEquals(
            PasswordImport.Mode.values().map { it.name },
            PortablePasswordImportMode.values().map { it.name }
        )
        assertEquals(
            Constants.CardLayouts.values().map { it.name },
            PortableCardLayout.values().map { it.name }
        )
    }

    @Test
    fun whitespaceOnlySearchIsNotAnActiveFilterAndEmptyStatesMatchJvmOrdering() {
        val emptyVault = PortableVaultState.EMPTY.copy(query = "  \t\n")
        assertFalse(emptyVault.hasActiveFilter)
        assertTrue(emptyVault.emptyMessage.contains("Add an entry"))

        val populated = PortableVaultState(
            tabs = listOf(PortableChip("Codes", 1, true, PortableVaultCategoryIds.OTP)),
            query = "git", cards = emptyList(), sortLabel = "Order", toast = "")
        assertTrue(populated.hasActiveFilter)
        assertTrue(populated.emptyMessage.contains("search"))
        assertFalse(populated.emptyMessage.contains("Add an entry"))
        assertEquals("No entries yet", emptyVault.copy(query = "git").emptyTitle)
    }

    @Test
    fun emptyActionUsesStableCategoryIdsRatherThanTranslatedLabels() {
        val email = PortableVaultState(
            tabs = listOf(PortableChip("Courriel", 0, true, PortableVaultCategoryIds.EMAILS)),
            query = "", cards = emptyList(), sortLabel = "Order", toast = "")
        assertEquals("Add email account", email.emptyActionLabel)

        val unrecognized = email.copy(tabs = listOf(PortableChip("Emails", 0, true)))
        assertEquals("Add an entry", unrecognized.emptyActionLabel)
    }

    @Test
    fun chipsCarryCountsAndSelectionWithoutRecomputingThem() {
        val selected = PortableChip("work", 3, true)
        assertTrue(selected.selected)
        assertEquals(3, selected.count)
        assertFalse(PortableChip("home", 0, false).selected)
    }

    @Test
    fun aSurfaceExposesOnlyVisibleEditableRows() {
        val surface = PortableSurfaceState(
            key = "editor",
            title = "Edit entry",
            sections = listOf(
                PortableSection("Identity", listOf(
                    PortableRow("issuer", "Issuer", "GitHub", "text"),
                    PortableRow("note", "Preserved", "untouched", "info")
                )),
                PortableSection("Disabled", listOf(
                    PortableRow("busy", "Save", kind = "action", enabled = false)
                ))
            )
        )
        assertEquals(listOf("issuer"), surface.interactiveRows.map { it.key })
    }

    @Test
    fun portableCardCanCopyDefaultsToHasCodeAndSupportsCredentialOverride() {
        val otp = PortableCard(
            index = 0, title = "GitHub", subtitle = "alice", concealedTitle = "alice",
            code = "123 456", previousCode = "", metadata = "TOTP · 20s", secondsLeft = 20,
            revealed = false, canStep = false, hasCode = true, mark = "GitHub")
        assertTrue(otp.canCopy)
        val note = otp.copy(hasCode = false, code = "", canCopy = true)
        assertFalse(note.hasCode)
        assertTrue(note.canCopy)
        val draft = PortableEntryDraft(kind = "TOTP", issuer = "Custom", thumbnail = "GitLab")
        assertEquals("GitLab", draft.withoutSecrets().thumbnail)
    }

    @Test
    fun portableEmailDraftsSynchronizeLegacyFlagsScrubSecretsAndRedactToString() {
        assertEquals(
            com.fairuniversal.offlineotp.Utilities.EmailMaterial.MAX_BYTES,
            PortableInputBounds.MAX_EMAIL_BYTES
        )
        val initialFields = listOf(
            PortableEmailField("protocol", "0", PortableEmailField.KIND_NUMBER),
            PortableEmailField("pop", "false", PortableEmailField.KIND_BOOLEAN),
            PortableEmailField("encryption", "0", PortableEmailField.KIND_NUMBER),
            PortableEmailField("starttls", "false", PortableEmailField.KIND_BOOLEAN),
            PortableEmailField("password", "top-secret", PortableEmailField.KIND_TEXT)
        )
        val popUpdated = PortableEmailField.updated(initialFields, 0, "1")
        assertEquals("true", popUpdated[1].value)
        val startTlsUpdated = PortableEmailField.updated(popUpdated, 3, "true")
        assertEquals("1", startTlsUpdated[2].value)

        val editDraft = PortableEmailEditDraft(
            issuer = "Work",
            label = "alice@example.com",
            account = startTlsUpdated,
            identities = listOf(listOf(PortableEmailField("password", "smtp-secret")))
        )
        assertFalse(editDraft.toString().contains("top-secret"))
        val scrubbedEdit = editDraft.withoutSecrets()
        assertEquals("", scrubbedEdit.account.first { it.name == "password" }.value)
        assertEquals("", scrubbedEdit.identities.single().single().value)

        val pwDraft = PortableEmailPasswordDraft(incoming = "in-secret", outgoing = listOf("out-1", "out-2"))
        assertFalse(pwDraft.toString().contains("in-secret"))
        assertEquals(PortableEmailPasswordDraft(incoming = "", outgoing = listOf("", "")), pwDraft.withoutSecrets())

        val settingsDraft = PortableEmailSettingsDraft(
            protocol = 0,
            incoming = PortableEmailConnectionDraft("imap.example.com", "993", 0, "alice", "1"),
            outgoing = listOf(PortableEmailConnectionDraft("smtp.example.com", "465", 0, "alice", "1")),
            identities = listOf(PortableEmailIdentityDraft("Alice", "alice@example.com")),
            accountName = "Work"
        )
        assertFalse(settingsDraft.toString().contains("imap.example.com"))
    }

    @Test
    fun portableEntryDragDirectionMovesOneNeighborStepOnlyPastMidpoint() {
        val visible = listOf(
            PortableEntryDragBounds(id = 10L, top = 0f, height = 60f),
            PortableEntryDragBounds(id = 20L, top = 68f, height = 60f),
            PortableEntryDragBounds(id = 30L, top = 136f, height = 60f)
        )
        val order = listOf(10L, 20L, 30L)
        assertEquals(0, portableEntryDragDirection(20L, pointerY = 40f, order = order, visible = visible))
        assertEquals(-1, portableEntryDragDirection(20L, pointerY = 20f, order = order, visible = visible))
        assertEquals(1, portableEntryDragDirection(20L, pointerY = 175f, order = order, visible = visible))
    }

    @Test
    fun portableCardDisclosesDetailAndRevealedBodyOnlyWhenRevealed() {
        val concealed = card(revealed = false).copy(
            detailLabel = "deploy@bastion.example.com:2222",
            revealedContent = "secret-note-body",
            isNote = true
        )
        assertEquals("", concealed.visibleDetailLabel())
        assertEquals("", concealed.visibleRevealedContent())
        assertFalse(concealed.toString().contains("bastion.example.com"))
        assertFalse(concealed.toString().contains("secret-note-body"))

        val revealed = concealed.copy(revealed = true)
        assertEquals("deploy@bastion.example.com:2222", revealed.visibleDetailLabel())
        assertEquals("secret-note-body", revealed.visibleRevealedContent())
        assertTrue(revealed.isNote)
        assertFalse(revealed.toString().contains("secret-note-body"))
    }

    @Test
    fun portableVaultStateDefaultsAndSortOptionsProjection() {
        val tenArg = PortableVaultState(
            listOf(PortableChip("All", 2, true)),
            "secret-query",
            listOf(card(revealed = false)),
            "Order",
            "",
            false,
            "1 / 2 entries"
        )
        assertTrue(tenArg.sortOptions.isEmpty())
        assertFalse(tenArg.toString().contains("secret-query"))

        val withSort = tenArg.copy(
            sortOptions = listOf(
                PortableChip("Order", -1, true),
                PortableChip("Issuer", -1, false)
            )
        )
        assertEquals(2, withSort.sortOptions.size)
        assertTrue(withSort.sortOptions.first().selected)
    }

    @Test
    fun portableCardSupportsCustomPeriodCountdownCounterEmailAnd21ArgCompatibility() {
        val legacy21 = PortableCard(
            0, "Example", "alice", "alice", "654 321", "", "TOTP",
            15, true, false, true, "Example", false,
            true, true, false, "", "", false, false
        )
        assertEquals(30, legacy21.periodSeconds)
        assertTrue(legacy21.showCountdown)
        assertEquals("", legacy21.counterLabel)
        assertFalse(legacy21.isEmail)
        assertEquals(0.5f, legacy21.countdownProgress)

        val sixtySec = legacy21.copy(periodSeconds = 60, secondsLeft = 15, showCountdown = false)
        assertEquals(0.25f, sixtySec.countdownProgress)
        assertFalse(sixtySec.showCountdown)

        // The frame carries the counter's own text; the line's wording is `PortableCardText`'s.
        val hotpEmail = legacy21.copy(counterLabel = "42", isEmail = true, secondsLeft = 0)
        assertEquals("42", hotpEmail.counterLabel)
        assertTrue(hotpEmail.isEmail)
        assertEquals(0f, hotpEmail.countdownProgress)

        assertEquals(32f, PortableCardLayout.COMPACT.thumbnailSizeDp)
        assertEquals(40f, PortableCardLayout.DEFAULT.thumbnailSizeDp)
        assertEquals(44f, PortableCardLayout.FULL.thumbnailSizeDp)

        val elevenArg = PortableVaultState(
            listOf(PortableChip("All", 1, true)),
            "",
            listOf(legacy21),
            "Order",
            "",
            false,
            "1 entries",
            listOf(PortableChip("Order", -1, true))
        )
        assertEquals(PortableLabelDisplay.TRUNCATE, elevenArg.labelDisplay)
        assertTrue(elevenArg.showThumbnails)

        val scrollHiddenThumbs = elevenArg.copy(labelDisplayName = "SCROLL", showThumbnails = false)
        assertEquals(PortableLabelDisplay.SCROLL, scrollHiddenThumbs.labelDisplay)
        assertTrue(scrollHiddenThumbs.labelDisplay.scrollLabels)
        assertEquals(1, scrollHiddenThumbs.labelDisplay.labelMaxLines(PortableCardLayout.FULL))
        assertFalse(scrollHiddenThumbs.showThumbnails)

        val multiline = elevenArg.copy(labelDisplayName = "MULTILINE")
        assertEquals(10, multiline.labelDisplay.labelMaxLines(PortableCardLayout.COMPACT))

        val legacy25 = PortableCard(
            0, "Example", "alice", "alice", "654 321", "", "TOTP",
            15, true, false, true, "Example", false,
            true, true, false, "", "", false, false,
            60, true, "", false
        )
        assertEquals("", legacy21.customPeriodLabel)
        assertEquals("60s period", legacy25.customPeriodLabel)

        val thirteenArg = PortableVaultState(
            listOf(PortableChip("All", 1, true)),
            "",
            listOf(legacy25),
            "Order",
            "",
            false,
            "1 entries",
            listOf(PortableChip("Order", -1, true)),
            "SCROLL",
            false
        )
        assertEquals(0, thirteenArg.labelSizeSp)
        assertTrue(thirteenArg.highlightExpiringTokens)
        assertEquals(
            com.fairuniversal.offlineotp.ui.portable.PortableTapMode.REVEAL,
            thirteenArg.tapSingle
        )
        assertEquals(
            com.fairuniversal.offlineotp.ui.portable.PortableTapMode.NOTHING,
            thirteenArg.tapDouble
        )
        assertEquals(18, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(18))
        assertEquals(0, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(0))
        assertEquals(12, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(7))
        assertEquals(24, com.fairuniversal.offlineotp.ui.portable.PortableTapMode.normalizeLabelSizeSp(99))
    }

    @Test
    fun aStoredCopyWithAGestureThisHostCannotPerformStillCopies() {
        // The phone's list preferences store `copy_background` and `send_keystrokes` beside `copy`.
        // Both are a copy; answering "no match" made an imported copy-on-tap reveal the secret where
        // the phone hides the app instead, and made a double-tap of send-keystrokes do nothing.
        fun read(raw: String?, fallback: PortableTapMode = PortableTapMode.NOTHING): PortableTapMode =
            PortableTapMode.fromName(raw, fallback)
        for (raw in listOf("COPY_BACKGROUND", "copy_background", " copy_background ", "SEND_KEYSTROKES",
                "send_keystrokes", "Copy_Background")) {
            assertEquals("$raw reads as a copy", PortableTapMode.COPY, read(raw))
            assertEquals(PortableTapMode.COPY, read(raw, PortableTapMode.REVEAL))
        }
        assertEquals(PortableTapMode.COPY, read("COPY"))
        assertEquals(PortableTapMode.COPY, read(" copy "))
        assertEquals(PortableTapMode.REVEAL, read("REVEAL"))
        assertEquals(PortableTapMode.NOTHING, read("NOTHING"))
        // A token nothing recognises still takes the caller's fallback rather than becoming a copy.
        assertEquals(PortableTapMode.REVEAL, read("OPEN", PortableTapMode.REVEAL))
        assertEquals(PortableTapMode.NOTHING, read("", PortableTapMode.NOTHING))
        assertEquals(PortableTapMode.NOTHING, read(null))
        // The stored spellings are named once, and the specialised ones do not enter the vocabulary.
        assertEquals("COPY_BACKGROUND", PortableTapMode.SPECIALIZED_COPY_BACKGROUND)
        assertEquals("SEND_KEYSTROKES", PortableTapMode.SPECIALIZED_SEND_KEYSTROKES)
        assertEquals(3, PortableTapMode.values().size)
        // The state a host renders reads the same token the same way, on both gestures.
        val state = PortableVaultState(
            listOf(PortableChip("All", -1, true)),
            "", emptyList(), "", "",
            tapSingleName = "copy_background", tapDoubleName = "send_keystrokes")
        assertEquals(PortableTapMode.COPY, state.tapSingle)
        assertEquals(PortableTapMode.COPY, state.tapDouble)
    }

    @Test
    fun savingAGestureKeepsTheStoredSpellingThisHostCannotPerform() {
        // Reading the phone's specialised copies as `COPY` is only half the rule: the dialog's Save must
        // not write `COPY` over the stored token, or the gesture the user chose on the phone is gone the
        // next time that vault is opened there.
        fun store(chosen: PortableTapMode, existing: String?) = PortableTapMode.storeToken(chosen, existing)
        for (stored in listOf("copy_background", "COPY_BACKGROUND", "send_keystrokes", "SEND_KEYSTROKES")) {
            assertEquals(stored, store(PortableTapMode.COPY, stored))
        }
        // Padding is not part of the token, so a padded one is stored trimmed.
        assertEquals("send_keystrokes", store(PortableTapMode.COPY, " send_keystrokes "))
        assertEquals("resolveStoredTapToken keeps the wire spelling",
            "copy_background", PortableTapMode.storeToken(PortableTapMode.COPY, "COPY_BACKGROUND").lowercase())
        // Any other choice replaces it: the user picked something else this time.
        assertEquals("REVEAL", store(PortableTapMode.REVEAL, "copy_background"))
        assertEquals("NOTHING", store(PortableTapMode.NOTHING, "copy_background"))
        assertEquals("COPY", store(PortableTapMode.COPY, "COPY"))
        assertEquals("COPY", store(PortableTapMode.COPY, "reveal"))
        // A missing, blank or unrecognised token is written as the chosen name rather than kept.
        assertEquals("COPY", store(PortableTapMode.COPY, null))
        assertEquals("COPY", store(PortableTapMode.COPY, ""))
        assertEquals("COPY", store(PortableTapMode.COPY, "   "))
        assertEquals("COPY", store(PortableTapMode.COPY, "copy_backgrounds"))
        assertEquals("COPY", store(PortableTapMode.COPY, "SEND_KEYS"))
        // Round trip: what a host stores, another host reads back as a copy.
        val storedByAnotherHost = store(PortableTapMode.COPY, "copy_background")
        assertEquals(PortableTapMode.COPY, PortableTapMode.fromName(storedByAnotherHost))
    }

    @Test
    fun portableBrandArtworkAndVectorParserMatchCoreCatalogAndEnforcePrivacy() {
        val concealed = card(revealed = false).copy(mark = "GitHub", concealedTitle = "alice@example.com")
        assertEquals("alice@example.com", concealed.visibleMark(hideIssuer = true))
        assertEquals("GitHub", concealed.visibleMark(hideIssuer = false))
        assertEquals("GitHub", concealed.copy(revealed = true).visibleMark(hideIssuer = true))

        assertEquals(0, PortableCardLayout.normalizeThumbnailSizeDp(0))
        assertEquals(20, PortableCardLayout.normalizeThumbnailSizeDp(12))
        assertEquals(42, PortableCardLayout.normalizeThumbnailSizeDp(42))
        assertEquals(96, PortableCardLayout.normalizeThumbnailSizeDp(120))
        assertEquals(40f, PortableCardLayout.DEFAULT.effectiveThumbnailSizeDp(0))
        assertEquals(48f, PortableCardLayout.DEFAULT.effectiveThumbnailSizeDp(48))

        for (name in com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog.NAMES) {
            if (name == com.fairuniversal.offlineotp.Utilities.ThumbnailCatalog.DEFAULT_NAME) {
                // The generator skips the letter tile by design: Default resolves to null and
                // every host renders the generic tile.
                assertEquals(null, com.fairuniversal.offlineotp.ui.portable.PortableThumbnailAssets.drawableFile(name))
                continue
            }
            // The one shared artwork table: every brand name resolves to a bundled drawable.
            assertTrue(
                com.fairuniversal.offlineotp.ui.portable.PortableThumbnailAssets.drawableFile(name) in
                    com.fairuniversal.offlineotp.ui.portable.PortableThumbnailAssets.files()
            )
        }
        assertEquals(
            null,
            com.fairuniversal.offlineotp.ui.portable.PortableThumbnailAssets.drawableFile("UnknownBrandXYZ")
        )

        val sampleXml = """
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                xmlns:aapt="http://schemas.android.com/aapt"
                android:width="24dp" android:height="24dp"
                android:viewportWidth="24" android:viewportHeight="24">
                <group android:translateX="2" android:scaleX="0.9" android:scaleY="0.9">
                    <clip-path android:pathData="M0,0h24v24h-24z"/>
                    <path android:fillType="evenOdd" android:strokeWidth="1.5" android:strokeColor="#FF112233"
                        android:pathData="M2 2 L10 2 A4 4 0 0114 6 c1,1 2,2 3,0 q1,-1 2,0 z">
                        <aapt:attr name="android:fillColor">
                            <gradient android:type="linear" android:startX="0" android:startY="0"
                                android:endX="24" android:endY="24">
                                <item android:offset="0" android:color="#FF336699"/>
                                <item android:offset="1" android:color="#FF66CC99"/>
                            </gradient>
                        </aapt:attr>
                    </path>
                </group>
            </vector>
        """.trimIndent()
        val parsed = com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument.parse(sampleXml)
        assertTrue(parsed != null && parsed.nodes.size == 1)
        assertEquals(null, com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument.parse("<!DOCTYPE foo><vector/>"))
        assertEquals(null, com.fairuniversal.offlineotp.ui.portable.PortableVectorDocument.parse("<svg/>"))
    }

    @Test
    fun portableVaultStateCarriesUnifiedToolGroupsAndSharedDialogContracts() {
        val state22 = PortableVaultState(
            listOf(PortableChip("OTP", 1, true)),
            "",
            listOf(card(revealed = false)),
            "Order",
            "",
            false,
            "1 entries",
            emptyList(),
            "TRUNCATE",
            true,
            0,
            true,
            "REVEAL",
            "NOTHING",
            0.5f,
            false,
            false,
            0,
            false
        )
        assertTrue(state22.toolGroups.isEmpty())

        val item = com.fairuniversal.offlineotp.ui.portable.PortableToolItem("about", "About OfflineOTP")
        assertTrue(item.enabled && item.interactive)
        assertEquals("", item.detail)
        val grouped = state22.copy(
            toolGroups = listOf(
                com.fairuniversal.offlineotp.ui.portable.PortableToolGroup("About", listOf(item))
            )
        )
        assertEquals(1, grouped.toolGroups.size)
        assertEquals("about", grouped.toolGroups.single().items.single().key)

        assertEquals(
            listOf("PIN", "COUNTER", "DELETE"),
            com.fairuniversal.offlineotp.ui.portable.PortableEntryDialogKind.values().map { it.name }
        )
        // The per-build catalogs live in ui-foundation (AboutLibraries); notice objects stay valid here.
        val libs = listOf(
            com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice(
                name = "Kotlin Standard Library",
                license = "Apache License 2.0",
                scope = "Desktop"
            )
        )
        assertTrue(libs.all { it.name.isNotBlank() && it.license.isNotBlank() })
    }
}
