#!/usr/bin/env python3
"""Generate Xcode's versioned input plist without mutating its processed app output."""
import argparse
import datetime as dt
import os
import plistlib
from pathlib import Path

AKST = dt.timezone(dt.timedelta(hours=-9))


def versions(epoch=None):
    instant = dt.datetime.now(dt.timezone.utc) if epoch is None else dt.datetime.fromtimestamp(int(epoch), dt.timezone.utc)
    local = instant.astimezone(AKST)
    day = (local.date() - dt.date(2020, 1, 1)).days + 1
    if not 1 <= day <= 9999:
        raise ValueError("Build timestamp is outside the supported native package version range")
    return {
        "OfflineOTPBuildVersion": local.strftime("V%Y-%m-%d-%H-%M"),
        "CFBundleShortVersionString": f"{local.year}.{local.month}.{local.day}",
        "CFBundleVersion": f"{day}.{local.hour}.{local.minute}",
    }


def stamp(path, epoch=None):
    with path.open("rb") as source:
        info = plistlib.load(source)
    info.update(versions(epoch))
    with path.open("wb") as output:
        plistlib.dump(info, output, fmt=plistlib.FMT_BINARY)


def generate(source, destination, epoch=None):
    # Only the declared derived output is writable in the Xcode script sandbox.
    with source.open("rb") as input_file:
        info = plistlib.load(input_file)
    info.update(versions(epoch))
    destination.parent.mkdir(parents=True, exist_ok=True)
    with destination.open("wb") as output:
        plistlib.dump(info, output, fmt=plistlib.FMT_XML)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--generate", action="store_true", help="Use declared Xcode script input/output files")
    args = parser.parse_args()
    if args.generate:
        generate(Path(os.environ["SCRIPT_INPUT_FILE_0"]), Path(os.environ["SCRIPT_OUTPUT_FILE_0"]),
                 os.environ.get("SOURCE_DATE_EPOCH"))
    else:
        stamp(Path(os.environ["TARGET_BUILD_DIR"]) / os.environ["INFOPLIST_PATH"],
              os.environ.get("SOURCE_DATE_EPOCH"))
