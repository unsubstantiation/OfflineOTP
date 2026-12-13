"""Production host adapters may not reacquire Compose widget/layout/text-style ownership.

This is an import/qualified-name regression fence, not a resolved call graph or runtime proof.
Native window size and raw scanner viewport sizing are lifecycle/capability parameters, not
application page layouts. Keep those narrow exceptions explicit.
"""
import re
import unittest
import importlib.util
from pathlib import Path

spec = importlib.util.spec_from_file_location('gui_census_ownership', Path(__file__).resolve().parents[1] / 'audit_gui_sources.py')
census = importlib.util.module_from_spec(spec)
spec.loader.exec_module(census)
source_paths, strip_noncode = census.source_paths, census.strip_noncode


class NativeWidgetOwnershipTest(unittest.TestCase):
    def test_compose_widgets_layouts_and_text_styles_only_live_in_common(self):
        violations = []
        for path in source_paths():
            if path.suffix != '.kt' or 'commonMain' in path.parts:
                continue
            code = strip_noncode(path.read_text())
            for line in code.splitlines():
                # Imports and fully-qualified calls both count; aliases/wildcards cannot escape.
                if re.search(r'\bandroidx\.compose\.(?:material\w*\.|foundation\.(?:layout|text)\.|ui\.text\.)', line):
                    if line.strip() == 'import androidx.compose.foundation.layout.fillMaxSize' and path.name == 'ScannerComposeView.kt':
                        continue  # Raw camera preview fills the common scanner's native-preview slot.
                    violations.append(f'{path}:{line.strip()}')
        self.assertEqual([], violations)
