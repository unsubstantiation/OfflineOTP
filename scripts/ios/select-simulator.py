#!/usr/bin/env python3
"""Select an available iPhone from `xcrun simctl list devices available -j` on stdin.

Print exactly one simulator UUID for xcodebuild. Prefer the newest installed iOS runtime,
then a booted device and finally a stable name/UUID ordering. Never create or erase devices.
"""
import json
import re
import sys
import uuid


RUNTIME = re.compile(r"^com\.apple\.CoreSimulator\.SimRuntime\.iOS-(\d+(?:-\d+)*)$")


def select(data):
    if not isinstance(data, dict) or not isinstance(data.get("devices"), dict):
        raise ValueError("simctl output is missing the devices map")
    candidates = []
    for runtime, devices in data["devices"].items():
        match = RUNTIME.fullmatch(runtime)
        if not match or not isinstance(devices, list):
            continue
        version = tuple(int(part) for part in match.group(1).split("-"))
        for device in devices:
            if not isinstance(device, dict) or device.get("isAvailable") is not True:
                continue
            name = device.get("name")
            if not isinstance(name, str) or not name.startswith("iPhone "):
                continue
            try:
                identifier = str(uuid.UUID(device.get("udid", ""))).upper()
            except (ValueError, AttributeError, TypeError):
                continue
            candidates.append((version, device.get("state") == "Booted", name, identifier))
    if not candidates:
        raise ValueError("no available iPhone simulator with an iOS runtime was found")
    return max(candidates)[3]


def main():
    try:
        data = json.load(sys.stdin)
        print(select(data))
    except (ValueError, OSError) as error:
        print(f"Simulator selection failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
