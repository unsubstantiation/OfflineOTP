# Code-sharing follow-up — 2026-12-15

## Scope and method

Reviewed the previous cross-platform sharing audit, then compared repeated Kotlin production blocks
across shared-domain, core, UI, Android and desktop. Traced credential limits through the portable
record reader, material codec and JVM adapters; compared the two Apple filesystem writers and their
ownership/sync behavior. This is a bounded source audit, not a claim that every possible duplication
in the repository has been eliminated.

## Workable chunks

- [x] **Credential material limits:** make the shared material codec own the existing password,
  email and SSH payload limits. Point the portable entry reader and JVM material adapters at those
  constants, without coupling the password payload limit to the coincidentally equal browser CSV
  input limit. Keep the extra four bytes accepted by the legacy SSH material decoder; the entry
  document limit remains unchanged.
- [x] **JVM entry validation:** use one per-kind decoded payload limit function for both the JSON
  parser's pre-decode bound and the validated entry's owned-copy check. Neither validation layer
  is removed, and secret ownership and cleanup are unchanged.
- [x] **Apple byte writes:** share the identical partial-write/EINTR loop used for atomic vault and
  managed backup files. File creation, protection, fsync, close, promotion and cleanup remain with
  each caller, because their security and durability contracts differ.
- [x] **Regression coverage and parity guard:** add per-kind JVM checks, full-size canonical and
  legacy SSH framing checks, an Apple write/error test, and update the Swift parity source guard to
  check the actual shared owner and its adapters.

## Deliberately retained boundaries

Desktop import/restore controllers have similar asynchronous handoff code, but differ in authority,
input handling and cancellation; a superficial extraction could change secret cleanup or stale-result
behavior. UI editor signatures and artwork-picker callbacks carry different state and busy semantics,
so a generic wrapper would add coupling without removing the meaningful differences. The standalone
Swift package cannot depend on the Kotlin framework; its mirrored constants remain checked by source
parity tests. Android crypto facade signatures are compatibility adapters, not independent algorithms.

## Verification and limitations

- Sandbox core compile/test: 444 passed.
- Sandbox shared/contract runner: 427 passed; 466 artwork marks parsed and rendered.
- Full-size canonical and legacy SSH framing boundary checks passed on the sandbox JVM.
- 46 targeted Python source/parity tests passed; shared-boundary and build-input checks passed.
- The added Apple test and Kotlin/Native compilation were not run: Apple/Xcode tooling is unavailable
  in this Linux environment. Sandbox tests are not a substitute for Gradle, platform builds, or device
  verification.
