package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.Database.Entry

/**
 * The one rule for entries that arrive in a restore or an import: they are shown, not concealed.
 *
 * [Entry.areDetailsVisible] is the legacy privacy button's state, persisted as `details_visible`.
 * A document without the field means *concealed*, and that stays true — the format is unchanged and
 * every reader keeps reading it the same way. But a concealed row loses everything except the
 * Reveal button: `VaultProjection` drops the code, the tags, the counter, the timings and every copy,
 * edit and account affordance before the card is built, and the frame's own command gate refuses
 * those actions for an entry that is not visible. So a vault whose entries were written by a version
 * that never emitted the field — an older backup, a plain export, an andOTP or FairEmail migration —
 * would restore into a list where every account shows one button and nothing else until the user
 * presses Reveal once per entry.
 *
 * Restoring is an authenticated, in-session act on the user's own vault, so the entries it installs
 * are adopted visible: the same state a Reveal press would have persisted, and the state the user
 * would have reached anyway. The privacy button that wrote the concealed state is retired, so an
 * entry that still carries `false` in a pre-existing vault is the only thing this can reveal, and it
 * stays hideable from the card itself.
 *
 * Callers pass the entries they are about to install or adopt, never the vault's current entries:
 * a restore that merges keeps the entries the vault already holds exactly as they are, hidden ones
 * included.
 */
object RestoredEntries {

    /** Marks [entries] visible in place; the entries keep their identity, order and metadata. */
    @JvmStatic
    fun show(entries: Collection<Entry>) {
        for (entry in entries) if (!entry.areDetailsVisible()) entry.setDetailsVisible(true)
    }
}
