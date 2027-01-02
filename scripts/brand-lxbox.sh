#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/upstream/LxBox/app"

STRINGS="$APP/android/app/src/main/res/values/strings.xml"
GRADLE="$APP/android/app/build.gradle.kts"

python3 - "$STRINGS" "$GRADLE" <<'PY'
from pathlib import Path
import sys

strings = Path(sys.argv[1])
gradle = Path(sys.argv[2])

s = strings.read_text(encoding="utf-8")
old = '<string name="app_name" translatable="false">L×Box</string>'
new = '<string name="app_name" translatable="false">牛逼VPN</string>'
if new not in s:
    if old not in s:
        raise SystemExit("Expected upstream app_name was not found; refusing an unsafe patch.")
    strings.write_text(s.replace(old, new, 1), encoding="utf-8")

g = gradle.read_text(encoding="utf-8")
old_id = 'applicationId = "com.leadaxe.lxbox"'
new_id = 'applicationId = "com.niubi.vpn"'
if new_id not in g:
    if old_id not in g:
        raise SystemExit("Expected upstream applicationId was not found; refusing an unsafe patch.")
    gradle.write_text(g.replace(old_id, new_id, 1), encoding="utf-8")

print("Brand overlay applied: 牛逼VPN / com.niubi.vpn")
PY
