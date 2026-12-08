# SPDX-License-Identifier: GPL-3.0-or-later
"""Writes the test signing key from repository secrets to a file and exports its path and password.

The secrets were set from Windows (PowerShell), which can add a byte-order mark, carriage returns or
spaces. Those are stripped here. Nothing secret is printed.
Usage: python3 -I decode_test_key.py OUTPUT_PATH   (env: TEST_KEYSTORE_BASE64, TEST_KEYSTORE_PASSWORD)
Exit code 2 when the secret is not set (for example pull requests from forks).
"""
import base64
import os
import re
import sys

out = sys.argv[1]
b64 = os.environ.get("TEST_KEYSTORE_BASE64", "")
password = os.environ.get("TEST_KEYSTORE_PASSWORD", "")
if not b64.strip():
    sys.exit(2)
b64 = re.sub(r"[^A-Za-z0-9+/=]", "", b64)
# The test key password is 32 letters/digits; anything else is an encoding artefact from Windows.
password = re.sub(r"[^A-Za-z0-9]", "", password)
data = base64.b64decode(b64, validate=True)
with open(out, "wb") as f:
    f.write(data)
with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as env:
    env.write(f"TEST_KEYSTORE_PATH={out}\n")
    env.write(f"TEST_KEYSTORE_PASSWORD={password}\n")
print(f"test key written ({len(data)} bytes)")
