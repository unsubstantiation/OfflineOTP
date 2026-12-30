"""Regression guards for coordinated pins; these do not replace real platform builds."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]


class DependencyCompatibilityTest(unittest.TestCase):
    def test_kotlin_gradle_agp_stay_within_documented_supported_range(self):
        root = (ROOT / "build.gradle").read_text()
        self.assertIn("kotlin-gradle-plugin:2.4.21", root)
        self.assertIn("com.android.tools.build:gradle:9.3.1", root)
        self.assertIn("gradle-9.7.0-all.zip", (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text())

    def test_actual_compose_libraries_are_pinned_not_just_the_plugin(self):
        for module in ("ui-foundation",):
            text = (ROOT / module / "build.gradle").read_text()
            for coordinate in ("runtime:runtime:1.12.2", "foundation:foundation:1.12.2",
                               "ui:ui:1.12.2"):
                self.assertIn("org.jetbrains.compose." + coordinate, text)
            # Material 3 was removed: the shared UI now renders through its own Forest* widgets
            # built on the foundation/ui primitives, so no material3 artifact is declared.
            self.assertNotIn("material3", text)
            self.assertNotIn("implementation compose.", text)
        desktop = (ROOT / "desktop-compose/build.gradle").read_text()
        self.assertIn("implementation(compose.desktop.currentOs) { version { strictly '1.12.2' } }", desktop)

    def test_apple_default_toolchain_supports_the_pinned_packages(self):
        text = (ROOT / ".github/workflows/ios.yml").read_text()
        self.assertIn("inputs.runner || 'macos-26'", text)
        self.assertIn("< (6, 2)", text)
        project = (ROOT / "ios/project.yml").read_text()
        self.assertIn("c7413d967b97aae67c46452bf7645bdb7b200e8e", project)  # SwiftLog 1.17.2
