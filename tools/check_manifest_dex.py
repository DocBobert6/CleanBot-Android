#!/usr/bin/env python3
"""Fail the build if a manifest-declared component does not resolve in
the built dex.

This catches the class of failure where the manifest names an
application or activity class that does not exist in the APK (for
example a wrong package on the application class), which crashes the
app before anything draws — and which the crash handler itself cannot
report if the missing class is the handler.

Usage:
  python3 tools/check_manifest_dex.py app/src/main/AndroidManifest.xml \\
      app/build/outputs/apk/debug/app-debug.apk [package]

The package name is taken from the manifest's `package` attribute when
present; modern manifests omit it (the package lives in
app/build.gradle.kts as `namespace`), so pass it explicitly in that case.
"""

import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, __file__.rsplit("/", 1)[0])

from dexutil import dex_files_in_apk

ANDROID_NS = "http://schemas.android.com/apk/res/android"


def resolve_class_name(package, name):
    if name.startswith("."):
        return package + name
    if "." in name:
        return name
    return package + "." + name


def descriptor(class_name):
    return "L" + class_name.replace(".", "/") + ";"


def check_shizuku_provider_authority(root, package):
    """v0.2.1 regression: the Shizuku provider authority MUST be exactly
    "<package>.shizuku". The server delivers its binder by looking the
    provider up by that name; v0.2.0 declared "<package>.shizuku.provider",
    the lookup found nothing, the binder was never delivered, and the
    bridge never showed as running on-device in any build. Returns a list
    of failure strings (empty when the authority is correct)."""
    failures = []
    expected = package + ".shizuku"
    for element in root.iter("provider"):
        name = element.get("{%s}name" % ANDROID_NS) or ""
        if "ShizukuProvider" not in name:
            continue
        authorities = element.get("{%s}authorities" % ANDROID_NS) or ""
        if authorities != expected:
            failures.append(
                "Shizuku provider authority is %r, must be exactly %r — "
                "the server looks the provider up by that name to deliver "
                "the binder" % (authorities, expected)
            )
    return failures


def main(argv):
    if len(argv) not in (3, 4):
        print("usage: check_manifest_dex.py <AndroidManifest.xml> <apk> [package]", file=sys.stderr)
        return 2
    manifest_path, apk_path = argv[1], argv[2]
    tree = ET.parse(manifest_path)
    root = tree.getroot()
    package = argv[3] if len(argv) == 4 else root.get("package")
    if not package:
        print("no package name: pass it as the third argument", file=sys.stderr)
        return 2
    authority_failures = check_shizuku_provider_authority(root, package)
    if authority_failures:
        print("manifest check FAILED:")
        for item in authority_failures:
            print("  " + item)
        return 1
    wanted = []
    for tag in ("application", "activity", "activity-alias", "service", "receiver", "provider"):
        for element in root.iter(tag):
            name = element.get("{%s}name" % ANDROID_NS)
            if name:
                wanted.append((tag, resolve_class_name(package, name)))
    if not wanted:
        print("no components declared in the manifest")
        return 1
    known = set()
    for dex in dex_files_in_apk(apk_path):
        known.update(dex.strings)
        known.update(dex.types)
    missing = []
    for tag, class_name in wanted:
        if descriptor(class_name) not in known:
            missing.append("%s %s" % (tag, class_name))
    if missing:
        print("manifest check FAILED: these components do not resolve in the dex:")
        for item in missing:
            print("  " + item)
        return 1
    print("manifest check passed: %d component(s) resolve in the dex." % len(wanted))
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
