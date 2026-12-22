#!/usr/bin/env python3
"""Republish what failed in an `xcodebuild test` log as check-run annotations.

The job log and the result bundle are not reachable from every reader of a run; annotations are.
GitHub keeps ten error annotations per step, so one annotation names every failing test and the
rest carry the first distinct diagnostics: compiler errors, assertion failures and crashes.

Usage: report-test-failures.py LOG
"""
import os
import re
import sys

LIMIT = 10
DIAGNOSTIC = re.compile(
    r":\d+(?::\d+)?: (?:fatal )?error: |^(?:xcodebuild: )?(?:fatal )?error: |: Fatal error: |"
    r"^Restarting after unexpected exit|recorded an issue|^Testing failed:")
FAILED_CASE = re.compile(r"^Test Case '-\[(?:\S+\.)?(\w+) (\w+)\]' failed")
LISTED_CASE = re.compile(r"^\s+(\S+?)(?:\(\))?$")


def report(lines, root=""):
    """The annotation messages for the log [lines]; [root] is stripped from file paths."""
    failed, diagnostics, listing = [], [], False
    for line in lines:
        line = line.rstrip()
        case = FAILED_CASE.match(line)
        listed = LISTED_CASE.match(line) if listing else None
        # A test that crashed has no "failed" line; the closing summary still lists it.
        listing = line.endswith("Failing tests:") or listed is not None
        name = "%s.%s" % case.groups() if case else listed.group(1) if listed else None
        if name:
            if name not in failed:
                failed.append(name)
        elif DIAGNOSTIC.search(line):
            text = line.replace(root, "") if root else line
            if text not in diagnostics:
                diagnostics.append(text)
    messages = ["Failing tests (%d): %s" % (len(failed), ", ".join(failed))] if failed else []
    messages += diagnostics[:LIMIT - len(messages)]
    # Nothing shaped like a diagnostic: the end of the log is all there is to show.
    return messages or [line for line in lines if line.strip()][-LIMIT:]


def annotation(message):
    escaped = message[:4000].replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
    return "::error title=Xcode tests::" + escaped


def main(argv):
    if len(argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    try:
        with open(argv[1], encoding="utf-8", errors="replace") as log:
            lines = log.read().splitlines()
    except OSError:
        print(annotation("the run wrote no log at " + argv[1]))
        return 0
    root = os.environ.get("GITHUB_WORKSPACE", "")
    for message in report(lines, root + "/" if root else ""):
        print(annotation(message))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
