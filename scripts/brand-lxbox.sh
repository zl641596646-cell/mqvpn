#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="$ROOT/upstream/LxBox/app"

STRINGS="$APP/android/app/src/main/res/values/strings.xml"
GRADLE="$APP/android/app/build.gradle.kts"
ZH_STRINGS="$APP/android/app/src/main/res/values-zh/strings.xml"
ZH_UI="$APP/assets/l10n/zh/ui.json"
MAIN_DART="$APP/lib/main.dart"
HOME_SCREEN="$APP/lib/screens/home_screen.dart"
NODE_LIST="$APP/lib/screens/home/widgets/node_list.dart"

python3 - "$STRINGS" "$GRADLE" "$MAIN_DART" <<'PY'
from pathlib import Path
import sys

strings = Path(sys.argv[1])
gradle = Path(sys.argv[2])
main_dart = Path(sys.argv[3])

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
zh = Path(sys.argv[1]).parents[1] / "values-zh" / "strings.xml"
if zh.exists():
    text = zh.read_text(encoding="utf-8")
    zh.write_text(text.replace("L×Box", "牛逼VPN"), encoding="utf-8")

ui = Path(sys.argv[1]).parents[6] / "assets" / "l10n" / "zh" / "ui.json"
if ui.exists():
    import json
    data = json.loads(ui.read_text(encoding="utf-8"))
    def brand_values(value):
        if isinstance(value, str):
            # Translate a complete English sentence left untranslated upstream.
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

# Also brand Flutter task-switcher and accessibility title.
dart = main_dart.read_text(encoding="utf-8")
old_title = "title: " + chr(39) + "L×Box" + chr(39) + ","
new_title = "title: " + chr(39) + "牛逼VPN" + chr(39) + ","
if new_title not in dart:
    if old_title not in dart:
        raise SystemExit("Expected Flutter MaterialApp title was not found; refusing an unsafe patch.")
    main_dart.write_text(dart.replace(old_title, new_title, 1), encoding="utf-8")

# Verify required app identity before building.
if 'applicationId = "com.niubi.vpn"' not in gradle.read_text(encoding="utf-8"):
    raise SystemExit("Brand overlay did not set applicationId=com.niubi.vpn")
if "牛逼VPN" not in strings.read_text(encoding="utf-8"):
    raise SystemExit("Brand overlay did not set the Android launcher label")
if new_title not in main_dart.read_text(encoding="utf-8"):
    raise SystemExit("Brand overlay did not set the Flutter application title")

# Guard the upstream responsive layouts used on phones, tablets and TVs.
home = Path(sys.argv[3]).parents[0] / "screens" / "home_screen.dart"
nodes = Path(sys.argv[3]).parents[0] / "screens" / "home" / "widgets" / "node_list.dart"
if "LayoutBuilder" not in home.read_text(encoding="utf-8"):
    raise SystemExit("Responsive home layout (LayoutBuilder) is missing")
node_source = nodes.read_text(encoding="utf-8")
if "kNodeListTwoColumnsMinWidth = 600" not in node_source or "LayoutBuilder" not in node_source:
    raise SystemExit("Responsive node layout breakpoint (600dp) is missing")

print("Brand overlay applied and verified: 牛逼VPN / com.niubi.vpn; Chinese UI labels updated")
PY
