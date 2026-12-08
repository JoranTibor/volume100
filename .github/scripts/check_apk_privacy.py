#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Privacy guard for the built APK. Fails the CI build when:
  - the APK asks for a permission that is not in .github/privacy/allowed-permissions.txt
  - another app could start a part of the app that is not in allowed-exported.txt
  - an accessibility service asks for more than filtering keys (screen content, gestures, ...)
  - EmojiCompat would contact the Google Play font service at start-up
Usage: check_apk_privacy.py <aapt2> <apk> <privacy-dir> debug|release
In a release build, parts marked debug-only in allowed-exported.txt are not allowed.
"""
import re
import subprocess
import sys
import zipfile
from pathlib import Path

ANDROID = "http://schemas.android.com/apk/res/android:"
COMPONENTS = {"activity", "activity-alias", "service", "receiver", "provider"}
# Accessibility flags we allow: flagRequestFilterKeyEvents (0x20) only.
ALLOWED_A11Y_FLAGS = 0x20
FORBIDDEN_A11Y_ATTRS = [
    "canRetrieveWindowContent", "canPerformGestures", "canTakeScreenshot",
    "canRequestTouchExplorationMode", "canRequestEnhancedWebAccessibility",
    "canControlMagnification", "canRequestFingerprintGestures",
]

errors = []


def read_list(path):
    items = []
    for line in Path(path).read_text().splitlines():
        line = line.split("#", 1)[0].strip()
        if line:
            items.append(line)
    return items


def aapt2(*args):
    return subprocess.run([AAPT2, *args], check=True, capture_output=True, text=True).stdout


def parse_xmltree(text):
    """Turns `aapt2 dump xmltree` output into nested dicts: {tag, attrs, children}."""
    root = {"tag": "#root", "attrs": {}, "children": []}
    stack = [(-1, root)]
    for raw in text.splitlines():
        indent = len(raw) - len(raw.lstrip())
        line = raw.strip()
        m = re.match(r"E: (\S+)", line)
        if m:
            while stack[-1][0] >= indent:
                stack.pop()
            node = {"tag": m.group(1), "attrs": {}, "children": []}
            stack[-1][1]["children"].append(node)
            stack.append((indent, node))
            continue
        m = re.match(r"A: (.+?)(?:\(0x[0-9a-fA-F]+\))?=(.*)$", line)
        if m:
            name = m.group(1).replace(ANDROID, "")
            value = re.sub(r'\s*\(Raw: .*\)$', "", m.group(2)).strip().strip('"')
            stack[-1][1]["attrs"][name] = value
    return root


def walk(node):
    yield node
    for c in node["children"]:
        yield from walk(c)


def is_true(v):
    if v is None:
        return False
    v = v.strip().lower()
    if v in ("true", "false"):
        return v == "true"
    m = re.search(r"0x([0-9a-f]+)$", v)
    if m:
        return int(m.group(1), 16) != 0
    return False


def to_int(v):
    m = re.search(r"(0x[0-9a-fA-F]+|\d+)$", v or "")
    return int(m.group(1), 0) if m else 0


def check_permissions(allowed):
    out = aapt2("dump", "permissions", APK)
    found = re.findall(r"uses-permission: name='([^']+)'", out)
    print("Permissions in the APK:")
    for p in found:
        ok = p in allowed
        print(f"  {'ok ' if ok else 'NEW'} {p}")
        if not ok:
            errors.append(f"Permission not on the allowed list: {p}")


def check_manifest(allowed_exported):
    tree = parse_xmltree(aapt2("dump", "xmltree", "--file", "AndroidManifest.xml", APK))
    print("Parts other apps can start (exported):")
    for node in walk(tree):
        if node["tag"] in COMPONENTS:
            name = node["attrs"].get("name", "?")
            exported_attr = node["attrs"].get("exported")
            has_filter = any(c["tag"] == "intent-filter" for c in node["children"])
            exported = is_true(exported_attr) if exported_attr is not None else (
                has_filter and node["tag"] != "provider")
            if not exported:
                continue
            perm = node["attrs"].get("permission", "-")
            ok = name in allowed_exported
            print(f"  {'ok ' if ok else 'NEW'} {node['tag']} {name}  (permission: {perm})")
            if not ok:
                errors.append(f"Exported {node['tag']} not on the allowed list: {name}")
        if node["tag"] == "meta-data" and "EmojiCompatInitializer" in node["attrs"].get("name", ""):
            errors.append("EmojiCompatInitializer is active: it asks Google Play services for an emoji font. "
                          "Remove it in AndroidManifest.xml (tools:node=\"remove\").")


def check_accessibility():
    with zipfile.ZipFile(APK) as z:
        xmls = [n for n in z.namelist() if n.startswith("res/") and n.endswith(".xml")]
    for name in xmls:
        try:
            tree = parse_xmltree(aapt2("dump", "xmltree", "--file", name, APK))
        except subprocess.CalledProcessError:
            continue
        for node in walk(tree):
            if node["tag"] != "accessibility-service":
                continue
            a = node["attrs"]
            print(f"Accessibility service config {name}:")
            for k, v in sorted(a.items()):
                print(f"  {k} = {v}")
            for attr in FORBIDDEN_A11Y_ATTRS:
                if is_true(a.get(attr)):
                    errors.append(f"Accessibility service asks for {attr} in {name}")
            extra = to_int(a.get("accessibilityFlags")) & ~ALLOWED_A11Y_FLAGS
            if extra:
                errors.append(f"Accessibility service has extra flags {hex(extra)} in {name} "
                              "(only flagRequestFilterKeyEvents is allowed)")


if __name__ == "__main__":
    AAPT2, APK, privacy_dir = sys.argv[1], sys.argv[2], Path(sys.argv[3])
    variant = sys.argv[4] if len(sys.argv) > 4 else "debug"
    exported = set()
    for line in read_list(privacy_dir / "allowed-exported.txt"):
        parts = line.split()
        if "debug-only" in parts[1:] and variant != "debug":
            continue
        exported.add(parts[0])
    print(f"Checking {APK} ({variant})")
    check_permissions(set(read_list(privacy_dir / "allowed-permissions.txt")))
    check_manifest(exported)
    check_accessibility()
    if errors:
        for e in errors:
            print(f"::error::{e}")
        sys.exit(1)
    print("Privacy check passed.")
