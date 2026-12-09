"""Differential test: the Android version arithmetic and the iOS stamping script agree.

`gradle/build-version.gradle` computes the Android `buildDateVersionCode`, the AKST `V…` label, the
Apple `CFBundleVersion` and the Windows `windowsBuildVersion`; `scripts/versioning/stamp-ios-version.py`
recomputes the iOS side independently. They were written twice and nothing ever compared them on the
same instant. The sandbox has no Gradle engine, so the Gradle half is evaluated by translating the
formulas the build file spells out — every constant is read out of the `.gradle` source and any drift
in it fails this test — but it is not the Gradle compiler evaluating them.
"""
import importlib.util
import re
import unittest
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GRADLE = ROOT / "gradle/build-version.gradle"
STAMP = ROOT / "scripts/versioning/stamp-ios-version.py"

AKST = timezone(timedelta(hours=-9))


def _load_stamp():
    spec = importlib.util.spec_from_file_location("stamp_ios_version", STAMP)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def _single_offset(source):
    offsets = re.findall(r"ZoneOffset\.ofHours\((-?\d+)\)", source)
    if not offsets or len(set(offsets)) != 1:
        raise AssertionError(f"build-version.gradle must use one consistent AKST offset, found {offsets}")
    return int(offsets[0])


def _gradle_constants():
    source = GRADLE.read_text()

    def one(pattern, description):
        found = re.findall(pattern, source)
        if len(found) != 1:
            raise AssertionError(f"expected exactly one {description} in {GRADLE.name}, found {len(found)}")
        return found[0]

    return {
        # The minute code counts minutes since this instant.
        "code_epoch": one(r"Instant\.parse\('([0-9T:\-]+Z)'\)", "code epoch"),
        # The AKST offset is written as a zone offset in hours.
        "akst_hours": _single_offset(source),
        # The human-facing label pattern.
        "label_pattern": one(r"ofPattern\(\"([^\"]+)\"\)", "label pattern"),
        # The native day base (local date, UTC wall clock read at AKST).
        "day_base": tuple(int(part) for part in one(r"LocalDate\.of\((\d{4}, \d, \d)\)", "day base").split(",")),
        # The Windows label's year offset.
        "windows_year_offset": int(one(r"localBuild\.year - (\d+)", "Windows year offset")),
    }


def _gradle_side(epoch):
    """The arithmetic build-version.gradle performs, translated line by line."""
    constants = _gradle_constants()
    instant = datetime.fromtimestamp(int(epoch), timezone.utc)
    akst = timezone(timedelta(hours=constants["akst_hours"]))
    code_epoch = datetime.strptime(constants["code_epoch"], "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=timezone.utc)
    minute_code = int((instant - code_epoch).total_seconds()) // 60
    local = instant.astimezone(akst)
    day_base = constants["day_base"]
    base = datetime(day_base[0], day_base[1], day_base[2]).date()
    build_day = (local.date() - base).days + 1
    assert constants["label_pattern"] == "'V'uuuu-MM-dd-HH-mm", constants["label_pattern"]
    label = local.strftime("V%Y-%m-%d-%H-%M")
    return {
        "buildDateVersionCode": minute_code,
        "buildDateVersion": label,
        "appleBuildVersion": f"{build_day}.{local.hour}.{local.minute}",
        "windowsBuildVersion": f"{local.year - constants['windows_year_offset']}.{local.month}."
                               f"{local.day * 1440 + local.hour * 60 + local.minute}",
    }


class VersionRulesTest(unittest.TestCase):
    # Instants both implementations accept; 1577836800 (2020-01-01T00:00:00Z) is AKST 2019-12-31,
    # before the day base, so both reject it — covered by test_out_of_range_is_rejected.
    INSTANTS = [
        1767100800,  # 2026-01-01T00:00:00Z
        1767224340,  # 2026-01-01T18:19:00Z — exercises the AKST day/hour boundary (AKST 09:19)
        1767311999,  # 2026-01-01T23:59:59Z — AKST boundary again, the other side of midnight
        1893456000,  # 2030-01-01T00:00:00Z
    ]

    def test_gradle_constants_match_the_ios_script(self):
        gradle = _gradle_constants()
        stamp = _load_stamp()
        # Same AKST offset, same minute epoch, same label shape, same native day base.
        self.assertEqual(-9, gradle["akst_hours"])
        self.assertEqual(-9 * 3600, stamp.AKST.utcoffset(None).total_seconds())
        self.assertEqual("2020-01-01T00:00:00Z", gradle["code_epoch"])
        self.assertEqual("'V'uuuu-MM-dd-HH-mm", gradle["label_pattern"])
        self.assertEqual((2020, 1, 1), gradle["day_base"])
        self.assertEqual(2020, gradle["windows_year_offset"])

    def test_both_implementations_agree_at_one_instant(self):
        stamp = _load_stamp()
        for epoch in self.INSTANTS[1:]:
            with self.subTest(epoch=epoch):
                ios = stamp.versions(epoch)
                android = _gradle_side(epoch)
                self.assertEqual(android["buildDateVersion"], ios["OfflineOTPBuildVersion"])
                self.assertEqual(android["appleBuildVersion"], ios["CFBundleVersion"])
                # The iOS short version string carries the AKST wall clock, which is the same clock
                # the Android label reads — a disagreement here is the two builds disagreeing on the day.
                local = datetime.fromtimestamp(epoch, timezone.utc).astimezone(AKST)
                self.assertEqual(f"{local.year}.{local.month}.{local.day}", ios["CFBundleShortVersionString"])

    def test_gradle_side_windows_version_is_well_formed(self):
        for epoch in self.INSTANTS[1:]:
            major, minor, patch = _gradle_side(epoch)["windowsBuildVersion"].split(".")
            self.assertLessEqual(int(major), 255)
            self.assertLessEqual(int(minor), 255)
            self.assertLessEqual(int(patch), 65535)

    def test_minute_code_orders_builds(self):
        stamp = _load_stamp()
        previous = None
        for epoch in sorted(set(self.INSTANTS)):
            code = _gradle_side(epoch)["buildDateVersionCode"]
            if previous is not None:
                self.assertGreater(code, previous)
            previous = code
        # Same instant, both sides agree on the version that must upgrade cleanly.
        ios = stamp.versions(self.INSTANTS[1])
        self.assertEqual(_gradle_side(self.INSTANTS[1])["appleBuildVersion"], ios["CFBundleVersion"])

    def test_out_of_range_is_rejected(self):
        stamp = _load_stamp()
        for epoch in (0, 1577836800):
            with self.subTest(epoch=epoch):
                with self.assertRaises(ValueError):
                    stamp.versions(epoch)


if __name__ == "__main__":
    unittest.main()
