import unittest
import host_sources

class ProbeTest(unittest.TestCase):
    def test_split_siblings_are_reachable(self):
        text = host_sources.read_main_activity()
        self.assertIn("class MainActivity", text)
        self.assertIn("fun <T : ComposeDialogHost> MainActivity.showTrackedPrompt", text)
        self.assertIn("internal fun MainActivity.publishComposeVault", text)
