#!/usr/bin/env python3
"""Summarize Gradle JUnit failures without printing captured stdout or changing test status."""
from pathlib import Path
import argparse
import os
import xml.etree.ElementTree as ET

MODULES = ('core', 'ui-model', 'desktop', 'desktop-compose', 'shared-domain')


def summarize(root: Path) -> str:
    lines = ['## Gradle test failures', '']
    found = failures = 0
    for module in MODULES:
        for report in sorted((root / module / 'build/test-results').glob('**/TEST-*.xml')):
            found += 1
            try:
                suite = ET.parse(report).getroot()
            except (OSError, ET.ParseError) as error:
                lines.append(f'- Could not read `{report.relative_to(root)}`: {error}')
                continue
            for case in suite.iter('testcase'):
                for problem in list(case.findall('failure')) + list(case.findall('error')):
                    failures += 1
                    name = f"{case.get('classname', '(unknown class)')}.{case.get('name', '(unknown test)')}"
                    lines.append(f'### {module}: {name}')
                    lines.append(f'Report: `{report.relative_to(root)}`')
                    message = (problem.get('message') or '').strip()
                    trace = (problem.text or '').strip()
                    detail = '\n'.join(part for part in (message, trace if trace != message else '') if part) or '(no failure detail)'
                    # Bound output and never include the report's captured system-out/system-err.
                    detail = '\n'.join(detail.splitlines()[:12])[:2500].replace('```', "'''")
                    lines.extend(['', '```text', detail, '```', ''])
    if not found:
        lines.append('No JUnit XML reports found. The build may have failed before tests ran.')
    elif not failures:
        lines.append(f'No failed test cases found in {found} JUnit XML reports; inspect the Gradle log for a non-test build failure.')
    else:
        lines.append(f'{failures} failure/error records in {found} JUnit XML reports.')
    return '\n'.join(lines) + '\n'


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--root', type=Path, default=Path.cwd())
    args = parser.parse_args()
    text = summarize(args.root)
    print(text, end='')
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a', encoding='utf-8') as stream:
            stream.write(text)


if __name__ == '__main__':
    main()
