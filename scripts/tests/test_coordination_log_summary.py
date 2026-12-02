"""Service diagnostics must never reproduce messages, environment values or filesystem URLs."""
import importlib.util
import json
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[2]
spec = importlib.util.spec_from_file_location('coordination_summary', ROOT / 'scripts/ios/summarize-coordination-log.py')
summary = importlib.util.module_from_spec(spec)
spec.loader.exec_module(summary)


class CoordinationLogSummaryTest(unittest.TestCase):
    def test_summarizes_categories_without_private_payloads(self):
        result = summary.summarize([
            json.dumps({'eventMessage': 'XPC connection denied for /private/SECRET/vault; bundle identifier not registered'}),
            json.dumps({'eventMessage': 'No such file /private/SECRET'}),
            'malformed private SECRET',
            json.dumps({'eventMessage': {'SECRET': 'private'}}),
        ])
        self.assertEqual({'events': 3, 'unparsed_lines': 1, 'connection': 1, 'permission': 1,
                          'registration': 1, 'missing_item': 1}, result)
        self.assertNotIn('SECRET', json.dumps(result))
        self.assertTrue(all(type(value) is int for value in result.values()))

    def test_empty_events_do_not_imply_success(self):
        result = summary.summarize(['', '[]', 'null'])
        self.assertEqual(0, result['events'])
        self.assertEqual(2, result['unparsed_lines'])
        self.assertNotIn('passed', result)

    def test_failure_collection_keeps_raw_logs_out_of_artifacts(self):
        workflow = (ROOT / '.github/workflows/kotlin-native-ios-validation.yml').read_text()
        block = workflow.split('- name: Summarize simulator coordination service diagnostics', 1)[1].split('- name: Summarize Kotlin test failures', 1)[0]
        self.assertIn("if: failure() && env.IOS_TEST_DEVICE != ''", block)
        self.assertIn('trap \'rm -f "$raw"\' EXIT', block)
        self.assertIn('python3 scripts/ios/summarize-coordination-log.py < "$raw"', block)
        self.assertNotIn('cat "$raw"', block)
        self.assertIn('log show --info --debug --last 10m --style ndjson', block)
        self.assertIn('cat reports/kotlin-native-ios/coordination-service-counts.json', block)
        self.assertLess(block.index('python3 scripts/ios/summarize-coordination-log.py'),
                        block.index('cat reports/kotlin-native-ios/coordination-service-counts.json'))
        self.assertNotIn('continue-on-error', workflow)
