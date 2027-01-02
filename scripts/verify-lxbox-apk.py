#!/usr/bin/env python3
"""Static smoke checks for the 牛逼VPN Android ARM64 APK."""
from __future__ import annotations

import argparse
import json
import re
import struct
import sys
import zipfile
from pathlib import Path


def read_string_pool(data: bytes, offset: int, header_size: int) -> list[str]:
    string_count, _style_count, flags, strings_start, _styles_start = struct.unpack_from(
        "<IIIII", data, offset + 8
    )
    offsets = struct.unpack_from("<" + "I" * string_count, data, offset + header_size)
    base = offset + strings_start
    utf8 = bool(flags & 0x100)
    result: list[str] = []

    def length8(pos: int) -> tuple[int, int]:
        first = data[pos]
        if first & 0x80:
            return (((first & 0x7F) << 8) | data[pos + 1], pos + 2)
        return first, pos + 1

    for relative in offsets:
        pos = base + relative
        if utf8:
            _utf16_len, pos = length8(pos)
            byte_len, pos = length8(pos)
            result.append(data[pos : pos + byte_len].decode("utf-8", "replace"))
        else:
            char_len = struct.unpack_from("<H", data, pos)[0]
            result.append(data[pos + 2 : pos + 2 + char_len * 2].decode("utf-16le", "replace"))
    return result


def parse_manifest(data: bytes) -> tuple[list[str], list[tuple[str, dict[str, str]]]]:
    if len(data) < 8 or struct.unpack_from("<H", data, 0)[0] != 0x0003:
        raise ValueError("AndroidManifest.xml is not binary Android XML")
    strings: list[str] = []
    elements: list[tuple[str, dict[str, str]]] = []
    offset = 8

    while offset + 8 <= len(data):
        chunk_type, header_size, chunk_size = struct.unpack_from("<HHI", data, offset)
        if chunk_size < 8 or offset + chunk_size > len(data):
            raise ValueError("Malformed AndroidManifest.xml chunk")
        if chunk_type == 0x0001:
            strings = read_string_pool(data, offset, header_size)
        elif chunk_type == 0x0102:
            if not strings:
                raise ValueError("Manifest element appeared before string pool")
            _ns, name_index = struct.unpack_from("<II", data, offset + 16)
            attr_start, attr_size, attr_count = struct.unpack_from("<HHH", data, offset + 24)
            tag = strings[name_index]
            attrs: dict[str, str] = {}
            attr_offset = offset + 16 + attr_start
            for index in range(attr_count):
                current = attr_offset + index * attr_size
                _attr_ns, attr_name, raw_value = struct.unpack_from("<III", data, current)
                _value_size, _res0, value_type, value_data = struct.unpack_from(
                    "<HBBI", data, current + 12
                )
                key = strings[attr_name]
                if raw_value != 0xFFFFFFFF and raw_value < len(strings):
                    value = strings[raw_value]
                elif value_type == 3 and value_data < len(strings):
                    value = strings[value_data]
                else:
                    value = str(value_data)
                attrs[key] = value
            elements.append((tag, attrs))
        offset += chunk_size

    if not strings or not elements:
        raise ValueError("Could not parse AndroidManifest.xml")
    return strings, elements


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--expected-package", default="com.niubi.vpn")
    args = parser.parse_args()
    apk = args.apk

    with zipfile.ZipFile(apk) as archive:
        bad_member = archive.testzip()
        if bad_member:
            raise SystemExit(f"APK ZIP integrity check failed: {bad_member}")
        names = set(archive.namelist())
        required = {
            "AndroidManifest.xml",
            "lib/arm64-v8a/libbox.so",
            "lib/arm64-v8a/libflutter.so",
            "assets/flutter_assets/assets/l10n/zh/ui.json",
        }
        missing = sorted(required - names)
        if missing:
            raise SystemExit("APK is missing required files: " + ", ".join(missing))

        manifest_strings, elements = parse_manifest(archive.read("AndroidManifest.xml"))
        manifest = next(attrs for tag, attrs in elements if tag == "manifest")
        if manifest.get("package") != args.expected_package:
            raise SystemExit(
                f"Unexpected applicationId: {manifest.get('package')!r}; "
                f"expected {args.expected_package!r}"
            )

        vpn_services = [
            attrs for tag, attrs in elements
            if tag == "service" and attrs.get("permission") == "android.permission.BIND_VPN_SERVICE"
        ]
        if not any("BoxVpnService" in attrs.get("name", "") for attrs in vpn_services):
            raise SystemExit("Android VPN service declaration was not found")

        ui = json.loads(archive.read("assets/flutter_assets/assets/l10n/zh/ui.json"))
        values: list[str] = []

        def collect(value: object) -> None:
            if isinstance(value, dict):
                for child in value.values():
                    collect(child)
            elif isinstance(value, list):
                for child in value:
                    collect(child)
            elif isinstance(value, str):
                values.append(value)

        collect(ui)
        translatable = [value for value in values if value.strip()]
        chinese = sum(bool(re.search(r"[\u4e00-\u9fff]", value)) for value in translatable)
        ratio = chinese / max(1, len(translatable))
        if ratio < 0.90:
            raise SystemExit(f"Chinese UI coverage unexpectedly low: {ratio:.1%}")

        untranslated = (
            "Start timed out after %1$d s (post-start did not finish, %2$d endpoints)"
        )
        if any(untranslated in value for value in translatable):
            raise SystemExit("Known English sentence remains untranslated in zh/ui.json")

    print(f"APK smoke checks passed: {apk.name}")
    print(f"Package: {args.expected_package}")
    print("VPN service: declared with BIND_VPN_SERVICE")
    print("Native core: arm64-v8a/libbox.so")
    print(f"Chinese UI text coverage: {ratio:.1%}")
    print(f"APK size: {apk.stat().st_size:,} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
