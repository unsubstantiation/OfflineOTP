# What is still incomplete, and in what order it gets done

Written after the layout-convergence work (F1–F31 in
`docs/layout-consistency-audit-2026-11-20.md`). Each chunk is independently shippable, verified by
`python3 -m pytest scripts/tests` plus `scripts/kotlin-sandbox/run.sh`, and sized so one commit finishes
it. Priority is user-visible parity first, then dead code, then polish.

| # | Chunk | Why it matters | Size | Verifiable here? |
| --- | --- | --- | --- | --- |
| 1 | Desktop + Android get the `hide issuer` row the iPhone has | The one settings row the desktop could only reach inside another dialog; the row now exists on all three builds | S | Yes |
| 2 | One count label (`12 entries` / `3 of 12`), not two rules | The last F8 delta: Android builds it in the host, iOS in Swift, so "the same page" reads differently | S | Kotlin half yes, Swift half needs `kotlin-native` |
| 3 | Retire `Dialogs/ManualEntryDialog.kt` + `dialog_manual_entry.xml` | 657 lines of native form nothing shows; eleven guards read it (§F30) | M | Yes |
| 4 | Android backups page on the shared backups rows | The last page that is its own build's shape (F27 follow-up): no automatic-backup, no timestamp row | L | Partly — the flow needs a device |
| 5 | Android's secondary pages in the one vault frame | Every other build swaps pages in place; Android starts an activity per page (F25/F27 note) | L | No — device only |
| 6 | Desktop restore asks for the new password twice (F24) | A wizard step that contradicts the page it belongs to | M | Partly |
| 7 | Unlock screen's filled button contrast (F25 note) | Light theme reads as dark there | S | Kotlin half yes |
| 8 | Android hardware rows: enroll/remove/copy on the settings page | Already wired in the frame; the settings overview still lacks them | M | Yes |

## Landed in this pass

1. **`hide issuer` row.** `VaultSurfaceCatalogue` gained `HIDE_ISSUER` in the tools block (its paired
   shared row `hideIssuer` already existed), `VaultTool.HIDE_ISSUER` dispatches `VaultActions.onToggleHideIssuer`,
   the desktop frame calls `presenter.setHideIssuer` — the same preference its card-layout dialog writes —
   and Android flips `settings_key_hide_issuer` and republishes. The catalogue's `FEATURES` pair keeps the
   two vocabularies in one order, and the reachability guards forced both hosts to supply the callback
   rather than let the row advertise something nothing answers.
