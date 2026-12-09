# Inter — the app's only typeface (SIL OFL 1.1)

Upstream: https://github.com/rsms/inter (tag `v4.1`, commit series `4.1`).

* `InterVariable.ttf` — the unmodified master, `docs/font-files/InterVariable.ttf` from the v4.1
  tag. Its sha256 is pinned by `scripts/tests/test_inter_font.py`; if Inter is ever upgraded, bump
  the master, the pin and the instantiated weights together.
* `OFL.txt` — the SIL Open Font License 1.1 text, verbatim from upstream. Inter declares no
  Reserved Font Name, which is what lets us instance and name our static weights.
* Static instances (`inter_regular/medium/semibold/bold.ttf`, opsz 14, wght 400/500/600/700) are
  NOT stored here — they are generated into `ui-foundation/src/commonMain/composeResources/font/`
  (every Compose build, all platforms) and `app/src/main/res/font/` (Android XML views) by
  `python3 scripts/branding/instantiate-inter.py`, which needs `fonttools` (`pip install fonttools`)
  and is byte-deterministic. `--check` mode fails when a checked-in instance has gone stale.

Both targets ship the identical bytes; the guard fails on drift. No build downloads the font.
