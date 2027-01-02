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

# Chinese native strings and translated UI values should use the product name.
zh = strings.parents[1] / "values-zh" / "strings.xml"
if zh.exists():
    text = zh.read_text(encoding="utf-8")
    zh.write_text(text.replace("L×Box", "牛逼VPN"), encoding="utf-8")

ui = strings.parents[6] / "assets" / "l10n" / "zh" / "ui.json"
if ui.exists():
    import json
    data = json.loads(ui.read_text(encoding="utf-8"))

    def brand_values(value):
        if isinstance(value, str):
            # Fix a complete English sentence left untranslated by upstream zh resources.
            if value == "Start timed out after %1$d s (post-start did not finish, %2$d endpoints)":
                return "启动超时：启动后未能在 %1$d 秒内完成（%2$d 个端点）"
            return value.replace("L×Box", "牛逼VPN")
        if isinstance(value, list):
            return [brand_values(item) for item in value]
        if isinstance(value, dict):
            return {key: brand_values(item) for key, item in value.items()}
        return value

    # Translate values only; English source keys remain stable for lookup.
    for entry in data.values():
        if isinstance(entry, dict) and "value" in entry:
            entry["value"] = brand_values(entry["value"])
    ui.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

print("Brand overlay applied: 牛逼VPN / com.niubi.vpn; Chinese UI labels updated")
PY
