"""Common card policy ownership across native model projections, not runtime rendering proof."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]


class SharedVaultCardPolicyTest(unittest.TestCase):
    def test_jvm_and_ios_use_common_card_decisions(self):
        jvm = (ROOT / 'ui-model/src/jvmHostMain/kotlin/com/fairuniversal/offlineotp/ui/vault/VaultCards.kt').read_text()
        ios = (ROOT / 'ios/App/Sources/ComposeVaultHost.swift').read_text()
        for marker in ('pinRequired(', 'previousAllowed(', 'showCountdown(', 'copyable('):
            self.assertIn('VaultCardPolicy.' + marker, jvm)
            self.assertIn('VaultCardPolicy.shared.' + marker, ios)
        for marker in ('metadata(', 'subtitle(', 'counterLabel(', 'canStep('):
            self.assertIn('VaultCardPolicy.shared.' + marker, ios)
        self.assertNotIn('let nonDefaultPeriod =', ios)
        self.assertNotIn('var metadata = kind', ios)
        self.assertNotIn('copyable = when (kind)', jvm)
