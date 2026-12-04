package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableCardDetail
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The shared rule for the two lines a revealed card adds beside its title (`PortableCardDetail`). The
 * Apple host used to decide both in Swift and answered four of these cases differently; these are the
 * answers every host now gives.
 */
class PortableCardDetailTest {
    @Test fun theHiddenLabelWinsAndAnSshKeyFallsBackToItsConnection() {
        assertEquals("account", PortableCardDetail.detailLabel("account", "ssh://key@host"))
        assertEquals("ssh://key@host", PortableCardDetail.detailLabel("", "ssh://key@host"))
        assertEquals("", PortableCardDetail.detailLabel("", ""))
    }

    @Test fun aPublicKeyIsPrintedAsItsFirstLine() {
        assertEquals("ssh-ed25519 AAAA comment",
            PortableCardDetail.sshContent("ssh-ed25519 AAAA comment\nAAAAB3NzaC1lZDI1NTE5\n"))
        assertEquals("ssh-ed25519 AAAA comment", PortableCardDetail.sshContent("ssh-ed25519 AAAA comment"))
        assertEquals("", PortableCardDetail.sshContent(""))
    }

    @Test fun aMailAddressFallsBackToTheAccountName() {
        assertEquals("alice@example.com", PortableCardDetail.emailContent("alice@example.com", "alice"))
        assertEquals("alice", PortableCardDetail.emailContent("", "alice"))
        assertEquals("alice", PortableCardDetail.emailContent("   ", "alice"))
        assertEquals("", PortableCardDetail.emailContent("", ""))
    }

    @Test fun aPasswordEntryShowsItsSiteAndOnlyNamesItsColumnsOtherwise() {
        assertEquals("https://example.com", PortableCardDetail.passwordContent(
            "https://example.com", "", "", "url, username, password"))
        assertEquals("host.example", PortableCardDetail.passwordContent(
            "", "host.example", "", "host, username, password"))
        assertEquals("site.example", PortableCardDetail.passwordContent(
            "", "", "site.example", "site, username, password"))
        // No site column: the card names the columns it holds, never a value from another one.
        assertEquals("title, secret", PortableCardDetail.passwordContent(
            "", "", "", "title, secret"))
    }

    @Test fun anArchiveSaysWhatItIsAndHowLarge() {
        assertEquals("Password archive (0 bytes)", PortableCardDetail.archiveContent(0))
        assertEquals("Password archive (2048 bytes)", PortableCardDetail.archiveContent(2048))
    }
}
