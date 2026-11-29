#!/usr/bin/env python3
"""Select an installed, available iPhone from `simctl list devices available --json`.

Print its UDID only. Never download runtimes or silently skip tests on missing devices.
"""
import json
import re
import sys
import uuid


def select_device(payload):
    candidates = []
    for runtime, devices in payload.get("devices", {}).items():
        match = re.fullmatch(r"com\.apple\.CoreSimulator\.SimRuntime\.iOS-(\d+(?:-\d+)*)", runtime)
        if not match:
            continue
        version = tuple(map(int, match.group(1).split("-")))
        for device in devices:
            if not device.get("isAvailable") or not device.get("name", "").startswith("iPhone"):
                continue
            try:
                identifier = str(uuid.UUID(device["udid"]))
            except (KeyError, ValueError, TypeError, AttributeError):
                continue
            candidates.append((version, device.get("state") == "Booted", device["name"], identifier))
    if not candidates:
        raise ValueError("No available iPhone simulator; install an iOS runtime/device before running native tests.")
    return max(candidates)[3]


if __name__ == "__main__":
    try:
        print(select_device(json.load(sys.stdin)))
    except (ValueError, TypeError) as error:
        sys.exit(str(error))
