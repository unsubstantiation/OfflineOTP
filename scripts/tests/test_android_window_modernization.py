"""Source guards for non-deprecated window setup; device IME checks remain required."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/fairuniversal/offlineotp'


class AndroidWindowModernizationTest(unittest.TestCase):
    def test_themed_host_leaves_system_bar_color_to_theme(self):
        host = (APP / 'Activities/ThemedActivity.kt').read_text()
        self.assertNotIn('setNavigationBarColor(', host)
        self.assertIn('ActivityContentInsets.install(this)', host)
        theme = (ROOT / 'app/src/main/res/values/styles.xml').read_text()
        self.assertIn('name="android:navigationBarColor"', theme)

    def test_dialogs_own_insets_after_their_content_exists(self):
        # The native entry dialog that carried a window flag is gone; every Compose prompt sizes
        # itself for the keyboard instead, so the flag must not come back anywhere.
        # The AppCompat password dialog is deleted; a backup password now arrives through the shared
        # Compose prompts, which Compose sizes for the keyboard instead of a window flag.
        self.assertFalse((APP / 'Dialogs/PasswordEntryDialog.kt').exists())
        views = (ROOT / 'ui/src/androidMain/kotlin/com/fairuniversal/offlineotp/ui/host/ComposeDialogViews.kt').read_text()
        for prompt in ('class EncryptedExportComposeView(', 'class EncryptedRestorePasswordComposeView('):
            self.assertIn(prompt, views)
        self.assertNotIn('SOFT_INPUT_ADJUST_RESIZE', views)
        helper = (APP / 'Utilities/ActivityContentInsets.kt').read_text()
        self.assertIn('window.decorView.findViewById<View>(android.R.id.content)', helper)
        self.assertIn('WindowCompat.setDecorFitsSystemWindows(window, false)', helper)
        self.assertIn('WindowInsetsCompat.Type.ime()', helper)

    def test_entry_edit_uses_compiler_proven_non_null_values(self):
        """The edit form takes a non-null draft; nothing re-derives a secret that must not be blank."""
        source = (ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/ManualEntryInput.kt').read_text()
        self.assertNotIn('!!', source)
        self.assertNotIn('getSecretEncoded() ?: ""', source)
        self.assertIn('fun forEntryEdit(entry: Entry): ManualEntryInput', source)
