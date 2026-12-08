#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Fails when a library from a publisher outside allowed-dependency-groups.txt ends up in the app.
Usage: check_dependency_groups.py <allowed-groups.txt> <gradle-dependencies-output>...
"""
import re
import sys
from pathlib import Path

allowed = [l.split("#", 1)[0].strip() for l in Path(sys.argv[1]).read_text().splitlines()]
allowed = [a for a in allowed if a]


def ok(group):
    for a in allowed:
        if a.endswith(".*") and (group == a[:-2] or group.startswith(a[:-1])):
            return True
        if group == a:
            return True
    return False


libs = set()
for f in sys.argv[2:]:
    for line in Path(f).read_text().splitlines():
        m = re.match(r"^[|+\\ -]*--- ([\w.\-]+):([\w.\-]+)(?::|\s|$)", line)
        if m:
            libs.add((m.group(1), m.group(2)))

bad = sorted({g for g, _ in libs if not ok(g)})
print(f"{len(libs)} libraries from {len({g for g, _ in libs})} groups:")
for g, a in sorted(libs):
    print(f"  {'ok ' if ok(g) else 'NEW'} {g}:{a}")
for g in bad:
    print(f"::error::Library publisher not on the allowed list: {g}")
sys.exit(1 if bad else 0)
