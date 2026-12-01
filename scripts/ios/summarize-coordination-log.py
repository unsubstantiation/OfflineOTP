#!/usr/bin/env python3
"""Summarize simulator coordination service events without reproducing messages or paths.

Consumes `log show --style ndjson` on stdin. Counts are diagnostic only: they never
change test outcomes and zero events is not evidence that a service is healthy.
"""
import json
import sys

CATEGORIES = {
    "connection": ("connection", "xpc", "mach service"),
    "permission": ("denied", "sandbox", "not permitted", "not authorized"),
    "registration": ("registration", "not registered", "bundle identifier", "application identifier"),
    "missing_item": ("no such file", "not found", "does not exist"),
}


def summarize(lines):
    counts = {"events": 0, "unparsed_lines": 0, **{key: 0 for key in CATEGORIES}}
    for line in lines:
        if not line.strip():
            continue
        try:
            event = json.loads(line)
            if not isinstance(event, dict):
                raise ValueError()
        except (ValueError, TypeError):
            counts["unparsed_lines"] += 1
            continue
        counts["events"] += 1
        message = event.get("eventMessage", "")
        if not isinstance(message, str):
            continue
        message = message.lower()
        for category, terms in CATEGORIES.items():
            if any(term in message for term in terms):
                counts[category] += 1
    return counts


if __name__ == "__main__":
    print(json.dumps(summarize(sys.stdin), sort_keys=True))
