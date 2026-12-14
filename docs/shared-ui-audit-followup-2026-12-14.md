# Shared UI audit follow-up

This records the local source changes, not native platform certification.

- JVM and portable cards now use common render/code projections, including concealment
  of tokens, protected content and issuer-derived artwork. Host-specific inputs and
  native actions remain adapters.
- Manual editors share transition/removal admission, creation-only Steam parameters,
  and a typed, non-secret keep/replace/clear material plan. Adapters fetch previous
  material lazily only when the plan requires it. Cross-path fixtures cover transitions,
  metadata, optional secrets, independently replaced SSH keys and Steam.
  Portable SSH key edits preserve the supplied key bytes' whitespace and retain each
  omitted key; whitespace-only note replacement is not mistaken for an empty field.
- Common modal navigation rechecks the retained editor's identity after native cleanup
  before publishing an overlay. The host still owns effect execution and session authority.
- Desktop resolves its vault strings via the shared resolver. iOS uses shared locale
  resolution for a subset of existing vault wording; untranslated fields and unlock
  wording remain as before, with English fallback where translations are missing.

## Deliberately remaining work

The JVM manual form still uses its native `EntryDraft` adapter for final assembly. The
portable `EntryDraftCodec.submit` takes and returns complete serialized documents; using
it directly on JVM would create extra immutable copies of existing and replacement
credentials. A safe full convergence still needs a typed, bounded, explicitly disposable
material interface and parity verification of metadata, artwork, validation and secret
lifetime. The shared plan holds decisions only, not credential material; JSON
round-tripping is not an acceptable shortcut for this migration. Surface workflows also retain native identity, lifecycle, authorization, workers and OS effects;
the retained-editor guard is an incremental convergence, not a claim that all host
orchestration is shared.

The Kotlin/JVM sandbox and source guards do not validate real Gradle, Kotlin/Native or
Swift compilation, simulator/device behavior, Android runtime, or packaged applications.
The Swift framework boundary test and iOS locale integration need a native build. The
broad Python source suite has pre-existing failures; compare failure identities with a
matching baseline rather than treating it as green.
