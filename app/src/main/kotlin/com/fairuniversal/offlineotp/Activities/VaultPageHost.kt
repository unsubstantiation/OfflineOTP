package com.fairuniversal.offlineotp.Activities

/**
 * A secondary page the vault frame draws *over* its own content, instead of starting a window for it.
 *
 * Every other build swaps pages in place. Android started an activity per page, which is why the same
 * settings page had a toolbar of its own, its own task in the app switcher and a round trip through
 * `startActivityForResult` to get back to the vault. The pages that have moved onto the frame —
 * `AboutPageHost`, `HardwarePageHost` — have one thing in common and it is this contract: they are
 * open, they are closed, and nothing else about them concerns the frame.
 *
 * `MainActivity` keeps the open pages in one ordered list, so Back closes the page on top and the
 * frame's own behaviour resumes once nothing covers it, and destruction closes whatever is still up.
 * A page that joins the frame implements this and nothing in `MainActivity` changes: see
 * `docs/android-page-overlay-plan.md` for the two that have not moved yet and what each needs first.
 *
 * The host keeps the authority its page needs — session generation, pickers, secrets, feedback — so
 * this says nothing about who may do what, only where the pixels are.
 */
interface VaultPageHost {

    /** Whether the page is on screen. Opening an open page must not stack a second copy of it. */
    val isOpen: Boolean

    /** Takes the page down, releases whatever it held, and leaves the frame its own content. */
    fun close()
}
