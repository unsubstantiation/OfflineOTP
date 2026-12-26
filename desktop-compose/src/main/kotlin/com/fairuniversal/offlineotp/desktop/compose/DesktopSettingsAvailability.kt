package com.fairuniversal.offlineotp.desktop.compose

/**
 * The settings-page rows this window draws but cannot act on: one host fact, the snapshot's
 * `unavailable` set (docs/ui-convergence-plan.md, chunk C20 / DV-23).
 *
 * The shared page offers every row on every build; what varies is enablement. The phone applies all
 * three of these, and the desktop used to store what their forms wrote and apply none of it — a
 * toggle that stores a protection nothing enforces reads as protection, which is the one thing the
 * settings page must not do (chunk C5/C17 said the same about the iPhone). Each entry therefore
 * names the platform fact behind it:
 *
 * - `panicActions` — the trigger is Android's. `PanicResponderActivity` answers the Guardian
 *   Project `info.guardianproject.panic.action.TRIGGER` intent, and the Android build registers it.
 *   Nothing on a desktop window sends that intent, so the wipe/reset choices would never run.
 * - `screenPrivacy` — screenshot blocking and task-switcher hiding are window flags the phone sets
 *   with `FLAG_SECURE` (`ScreenshotPolicy`, re-applied from the save's `refreshScreenPrivacy`
 *   effect). Compose Desktop has no equivalent, so the shared three-facet form would store two
 *   protections nothing enforces. The facet this host does apply — lock when the window is
 *   backgrounded — keeps its own control in the auto-lock row, which the desktop wires
 *   (`DesktopAutoLockSettings` → `trySaveRelockOnBackground`, read by the window-deactivation
 *   handler).
 * - `inputProtection` — blocking accessibility services, blocking autofill and unlocking after an
 *   autofill are Android platform concepts; a JVM window has no accessibility-service inspection of
 *   its fields and no system autofill that could fill them.
 *
 * The stored values stay where they are: an import or an earlier build may have written them, and
 * the preferences catalog still carries their keys for a desktop-to-desktop move. If a future build
 * implements a facet, its row leaves this set in the same change that applies it — never before,
 * and never by leaving the row enabled and inert.
 */
internal val desktopUnavailableSettingsRows: Set<String> = setOf(
    "panicActions",
    "screenPrivacy",
    "inputProtection"
)
