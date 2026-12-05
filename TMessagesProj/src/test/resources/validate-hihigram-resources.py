#!/usr/bin/env python3
"""Validate Hihigram Extras EN/VI strings; optionally compile the scoped files with aapt2."""
import argparse
from collections import Counter
import os
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
RES = HERE.parents[1] / "main/res"
FORMAT = re.compile(r"%(?:\d+\$)?[-#+ 0,(<]*\d*(?:\.\d+)?(?:[tT][A-Za-z]|[a-zA-Z])")
EXTRA_KEYS = {"SendLockedCustomEmojiAsStickerInfo"}


def strings(directory):
    found = {}
    duplicates = set()
    for path in sorted(directory.glob("*.xml")):
        for item in ET.parse(path).getroot():
            if item.tag != "string":
                continue
            name = item.attrib["name"]
            if name in found:
                duplicates.add(name)
            found[name] = ("".join(item.itertext()), item.attrib.get("formatted") != "false", path)
    return found, duplicates


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aapt2", type=Path, help="Existing aapt2 executable; never downloaded")
    args = parser.parse_args()
    en, en_duplicates = strings(RES / "values")
    vi, vi_duplicates = strings(RES / "values-vi")
    keys = {key for key in en if key.startswith(("Hihigram", "CustomEmojiSendMode"))} | EXTRA_KEYS
    errors = []
    for name in sorted(keys):
        if name not in en or name not in vi:
            errors.append("Missing EN/VI key: " + name)
            continue
        if name in en_duplicates or name in vi_duplicates:
            errors.append("Duplicate EN/VI key: " + name)
        en_text, en_format, _ = en[name]
        vi_text, vi_format, _ = vi[name]
        if not en_text.strip() or not vi_text.strip():
            errors.append("Blank EN/VI value: " + name)
        if en_format != vi_format:
            errors.append("Mismatched formatted attribute: " + name)
        if en_format and Counter(FORMAT.findall(en_text)) != Counter(FORMAT.findall(vi_text)):
            errors.append("Mismatched format placeholders: " + name)
    if errors:
        raise SystemExit("\n".join(errors))
    print("PASS: " + str(len(keys)) + " EN/VI keys: XML, presence, scoped duplicates, nonblank values and format parity", flush=True)
    if args.aapt2:
        aapt2 = args.aapt2.resolve()
        if not aapt2.is_file():
            parser.error("--aapt2 must point to an existing executable")
        scoped_files = sorted({entry[name][2] for entry in (en, vi) for name in keys})
        parent = None
        if os.name == "nt" and os.environ.get("LOCALAPPDATA"):
            parent = Path(os.environ["LOCALAPPDATA"]) / "Temp/opencode"
            parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="hihigram-resources-", dir=parent) as directory:
            subprocess.run([str(aapt2), "compile", "-o", directory, *map(str, scoped_files)], check=True)
        print("PASS: aapt2 compiled " + str(len(scoped_files)) + " scoped resource files; temporary outputs removed")
    else:
        print("Not run: aapt2 compilation (pass --aapt2); no app linking or Android runtime validation")


if __name__ == "__main__":
    main()
