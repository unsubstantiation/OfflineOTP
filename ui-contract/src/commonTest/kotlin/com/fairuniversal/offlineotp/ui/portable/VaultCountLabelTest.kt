package com.fairuniversal.offlineotp.ui.portable

import kotlin.test.*

/** The vault's count sentence: three states, the empty one first, the noun the host's. */
class VaultCountLabelTest {

    @Test fun anEmptyVaultShowsNoCount() {
        assertEquals("", VaultCountLabel.of(0, 0, "entries"))
    }

    @Test fun aFilterThatMatchesNothingStillShowsTheTotal() {
        assertEquals("0 / 3 entries", VaultCountLabel.of(0, 3, "entries"))
    }

    @Test fun anUnfilteredVaultShowsOneNumber() {
        assertEquals("12 entries", VaultCountLabel.of(12, 12, "entries"))
    }

    @Test fun aFilteredVaultShowsBothNumbers() {
        assertEquals("3 / 12 entries", VaultCountLabel.of(3, 12, "entries"))
    }

    @Test fun theNounIsTheHostsWord() {
        assertEquals("3 / 12 Einträge", VaultCountLabel.of(3, 12, "Einträge"))
        assertEquals("1 Eintrag", VaultCountLabel.of(1, 1, "Eintrag"))
    }
}
