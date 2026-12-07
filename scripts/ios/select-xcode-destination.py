#!/usr/bin/env python3
"""Pick a simulator destination that xcodebuild itself offers for the scheme.

`xcodebuild -showdestinations` is the authority on what a test run can use. It is not the same
list `simctl list devices available` prints: an image can keep a runtime whose devices `simctl`
still reports as available while the selected Xcode refuses them, and the reverse. Naming a
device from the wrong list fails at `-destination` with

    xcodebuild: error: Unable to find a device matching the provided destination specifier

after the Kotlin simulator tests have already run on that same device — the job fails with exit
70 having proved nothing about the app tests.

Usage: select-xcode-destination.py [--prefer UDID] < destinations.txt

Reads the whole `-showdestinations` output (stdout and stderr, as captured) and prints one UDID to
pass as `-destination "platform=iOS Simulator,id=<udid>"`. The preferred device wins when
xcodebuild lists it; otherwise the newest listed iOS Simulator is used, so a run is never blocked
by a stale reference. A placeholder destination (`Any iOS Simulator Device`, whose id is not a
UDID) and any destination xcodebuild marks with `error:` are never returned.
"""
import argparse
import re
import sys
import uuid

DESTINATION = re.compile(r"\{[^}]*\}")
FIELD = re.compile(r"(\w+):([^,}]*)")
VERSION = re.compile(r"\d+")


def identifier(value):
    """The canonical (lower-case) form of a device UDID, or None when `value` is not one."""
    try:
        return str(uuid.UUID((value or "").strip()))
    except (ValueError, AttributeError):
        return None


def destinations(text):
    """Every usable iOS Simulator destination in a `-showdestinations` dump, as field maps."""
    found = []
    for match in DESTINATION.finditer(text):
        fields = {name: value.strip() for name, value in FIELD.findall(match.group(0))}
        if fields.get("platform") != "iOS Simulator":
            continue
        # An entry with `error:` describes a destination xcodebuild would reject, and the "Any iOS
        # Simulator Device" placeholder carries a dvtdevice-* id rather than a device UDID.
        if "error" in fields:
            continue
        canonical = identifier(fields.get("id", ""))
        if canonical is None:
            continue
        fields["id"] = fields["id"].strip()
        fields["key"] = canonical
        found.append(fields)
    return found


def select(text, prefer=""):
    """The UDID to test on: `prefer` when offered, else the newest iOS Simulator offered."""
    found = destinations(text)
    wanted = identifier(prefer)
    if wanted is not None:
        for fields in found:
            if fields["key"] == wanted:
                return fields["id"]
    if not found:
        raise ValueError(
            "xcodebuild offered no iOS Simulator destination; check `xcodebuild -showdestinations` "
            "for the scheme and install a runtime it supports.")

    def newest(fields):
        return (tuple(int(part) for part in VERSION.findall(fields.get("OS", ""))),
                fields.get("name", ""), fields["key"])

    return max(found, key=newest)["id"]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(add_help=True)
    parser.add_argument("--prefer", default="", help="UDID to use when xcodebuild lists it")
    arguments = parser.parse_args()
    try:
        print(select(sys.stdin.read(), arguments.prefer))
    except (ValueError, TypeError) as error:
        sys.exit(str(error))
