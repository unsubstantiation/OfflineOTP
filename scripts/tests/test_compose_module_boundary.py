"""A composable lambda only links where the Compose compiler plugin compiles it.

The 2026-12-17 field crash: a signed release build closed the app on **every** unlock, password and
biometric alike, with no vault drawn. The trace the app's own crash guard captured named it —

    NoSuchMethodError: No virtual method setContent(Lkotlin/jvm/functions/Function0;)V
      in class Landroidx/compose/ui/platform/ComposeView;
      at MainActivityVaultViewKt.publishComposeVault(MainActivityVaultView.kt:78)

— and it was not a rendering bug. `:app` applies no Compose compiler plugin; it builds host views and
hands them to `setContentView`. `@Composable` is a Kotlin *metadata* annotation, so the app module
still compiles against `ComposeView.setContent { }`: without the plugin the lambda stays a
`Function0` and `Content()` is called with no composer, and the mismatch only surfaces as
`NoSuchMethodError` at the first frame. The vault mount moved into `:ui` for that reason.

These guards state the rule that keeps it fixed: a module that mentions a composable applies the
plugin, and the app module mentions none of the toolkit at all.
"""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
COMPOSE_PLUGIN = 'org.jetbrains.kotlin.plugin.compose'


def modules():
    """Every Gradle module directory with Kotlin sources."""
    found = []
    for build in sorted(ROOT.glob('*/build.gradle')) + sorted(ROOT.glob('*/build.gradle.kts')):
        directory = build.parent
        if (directory / 'src').is_dir():
            found.append(directory)
    return found


def sources(module):
    for path in sorted((module / 'src').rglob('*.kt')):
        if '/build/' in path.as_posix():
            continue
        yield path


def mentions_compose(module):
    """Files that declare a composable or enter a composition by hand.

    Importing a Compose *type* is not enough to need the plugin (instrumentation tests use the
    Compose test rule that way); declaring `@Composable`, or writing a `setContent { }` lambda, is.
    """
    offenders = []
    for path in sources(module):
        text = path.read_text(encoding='utf-8')
        if '@Composable' in text or re.search(r'\bsetContent\s*\{', text):
            offenders.append(path)
    return offenders


class ComposeModuleBoundaryTest(unittest.TestCase):
    def test_every_module_that_mentions_compose_compiles_it(self):
        missing = []
        for module in modules():
            if not mentions_compose(module):
                continue
            build = module / 'build.gradle'
            applied = build.read_text(encoding='utf-8') if build.exists() else (module / 'build.gradle.kts').read_text(encoding='utf-8')
            if COMPOSE_PLUGIN not in applied:
                missing.append(
                    f"{module.relative_to(ROOT)} declares or calls a composable but does not apply "
                    f"{COMPOSE_PLUGIN}: a composable lambda compiled there links to a signature the "
                    f"runtime class does not declare (NoSuchMethodError at the first frame)"
                )
        self.assertEqual([], missing)

    def test_the_app_module_holds_no_compose_call(self):
        # The app builds the host views; every composition is owned by :ui, :ui-foundation or
        # :jvm-adapters. Reaching into the toolkit here is the regression this file exists for.
        app = ROOT / 'app/src/main/kotlin'
        offenders = []
        for path in sorted(app.rglob('*.kt')):
            text = path.read_text(encoding='utf-8')
            for number, line in enumerate(text.splitlines(), 1):
                if re.match(r'\s*import androidx\.compose\.', line) or re.search(r'\bsetContent\s*\{', line) \
                        or re.search(r'\bComposeView\s*\(', line):
                    offenders.append(f"{path.relative_to(ROOT)}:{number}: {line.strip()}")
        self.assertEqual([], offenders,
                         'the app module compiles without the Compose plugin; mount Compose from :ui')

    def test_the_vault_mount_lives_in_the_module_that_compiles_it(self):
        host = (ROOT / 'ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/VaultComposeHost.kt')
        text = host.read_text(encoding='utf-8')
        self.assertIn('fun vaultComposeView(context: Context, host: VaultViewHost): ComposeView', text)
        self.assertIn('setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)', text)
        self.assertIn('setContent { host.Content() }', text)
        # The artwork adaptation crosses the same boundary for the same reason.
        self.assertIn('fun vaultArtworkLoader(load: (String) -> Bitmap?): (String) -> ImageBitmap?', text)
        ui_build = (ROOT / 'ui-foundation/build.gradle').read_text(encoding='utf-8')
        self.assertIn(f"apply plugin: '{COMPOSE_PLUGIN}'", ui_build)

    def test_the_vault_publishes_through_that_mount(self):
        view = (ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp/Activities/MainActivityVaultView.kt').read_text(encoding='utf-8')
        self.assertIn('vaultComposeView(this, view)', view)
        self.assertIn('vaultArtworkLoader(artwork::load)', view)
        self.assertNotIn('setContent', view)
        self.assertIsNone(re.search(r'(?<![A-Za-z])ComposeView\(', view),
                          'the vault must not construct a ComposeView from the app module')
        self.assertNotIn('import androidx.compose', view)
        # The single mount point stays single: a second one would publish two compositions.
        self.assertEqual(1, view.count('vaultComposeView('))

    def test_the_device_suite_mounts_the_vault_the_same_way(self):
        # The instrumentation sources compile in the app module, so they hit the same missing
        # signature: the vault test mounts through the shared host, never a local setContent.
        test = (ROOT / 'app/src/androidTest/kotlin/com/fairuniversal/offlineotp/ComposeVaultDeviceTest.kt').read_text(encoding='utf-8')
        self.assertEqual(3, test.count('vaultComposeView(compose.activity, view)'))
        self.assertNotIn('setContent {', test)

    def test_the_sandbox_compiles_the_mount_it_is_asked_about(self):
        harness = (ROOT / 'scripts/kotlin-sandbox/run.sh').read_text(encoding='utf-8')
        self.assertIn('ui-foundation/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/VaultComposeHost.kt', harness)


class CompiledSignatureTest(unittest.TestCase):
    """The sandbox has a Compose stand-in, so the signature the app compiles against is reviewable."""

    def test_the_stand_in_declares_the_composable_overload(self):
        stub = (ROOT / 'scripts/kotlin-sandbox/stubs-compose/android/androidx/compose/ui/platform/ComposeView.kt').read_text(encoding='utf-8')
        self.assertIn('fun setContent(content: @Composable () -> Unit)', stub)


if __name__ == '__main__':
    unittest.main()
