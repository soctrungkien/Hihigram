"""Pack sdk_pysrc/ into the plugin SDK archives shipped in assets/plugins_pysdk.

The Java host (``PythonPluginsEngine``) unpacks ``sdk-<abi>.zip`` into the app's
files dir and then imports the SDK modules from there.  Two constraints come
from that side and are enforced here:

  - ``isSdkDirValid`` accepts a required module only as ``.so`` or ``.pyc``
    (see ``sdkModuleExists``), never as bare ``.py``.  So ``_sdk_version``,
    ``base_plugin`` and ``plugin_settings`` must ship precompiled.
  - The bytecode magic must match the embedded interpreter (Chaquopy 3.11), so
    this script refuses to run on any other Python version.

``v.txt`` is written both inside the archive and next to it, and is derived from
``_sdk_version.__version__`` so the two can never drift apart.

Usage:
    py -3.11 Tools/build-plugin-sdk-zip.py [--check]

``--check`` compares the archives' unpacked sources, bytecode headers and
version markers with the source tree without rebuilding them.
"""

from __future__ import annotations

import argparse
import hashlib
import importlib.util
import marshal
import py_compile
import re
import shutil
import sys
import tempfile
import zipfile
from pathlib import Path
from types import CodeType

ROOT = Path(__file__).resolve().parents[1]
SRC = ROOT / "sdk_pysrc"
OUT_DIR = ROOT / "TMessagesProj" / "src" / "plugin" / "assets" / "plugins_pysdk"
ABIS = ("arm64-v8a", "armeabi-v7a")

# Kept in sync with PythonPluginsEngine.SDK_REQUIRED_MODULES.
REQUIRED_MODULES = ("_sdk_version", "base_plugin", "plugin_settings")

REQUIRED_PYTHON = (3, 11)

# Zip members do not include source modification times.
ZIP_DATE_TIME = (1980, 1, 1, 0, 0, 0)


def read_version() -> str:
    text = (SRC / "_sdk_version.py").read_text(encoding="utf-8")
    match = re.search(r'^__version__\s*=\s*"([^"]+)"', text, re.MULTILINE)
    if not match:
        raise SystemExit("Could not find __version__ in sdk_pysrc/_sdk_version.py")
    return match.group(1)


def source_files() -> list[Path]:
    files = [
        path
        for path in SRC.rglob("*.py")
        if "__pycache__" not in path.parts
    ]
    return sorted(files, key=lambda path: path.relative_to(SRC).as_posix())


def normalize_source(data: bytes) -> bytes:
    """Canonicalize line endings so archives do not depend on the checkout OS.

    Windows checkouts (core.autocrlf=true) have CRLF in the working tree while
    CI has LF.  Archives are built and verified from LF bytes only, otherwise
    ``--check`` fails on one of the two platforms (and the .pyc source hashes
    would not match either).
    """
    return data.replace(b"\r\n", b"\n").replace(b"\r", b"\n")


def read_sources() -> dict[str, bytes]:
    return {
        path.relative_to(SRC).as_posix(): normalize_source(path.read_bytes())
        for path in source_files()
    }


def compile_required(stage: Path, sources: dict[str, bytes]) -> None:
    """Byte-compile the modules the host requires as .pyc."""
    for module in REQUIRED_MODULES:
        source_name = f"{module}.py"
        if source_name not in sources:
            raise SystemExit(f"Required module missing from sdk_pysrc: {source_name}")
        # Compile from the normalized bytes (not the working-tree file) so the
        # checked-hash header matches the .py that ships inside the archive.
        staged_source = stage / source_name
        staged_source.write_bytes(sources[source_name])
        # dont_write_bytecode-safe: write straight to the staging dir, and keep
        # the recorded filename relative so the archive carries no local paths.
        py_compile.compile(
            str(staged_source),
            cfile=str(stage / f"{module}.pyc"),
            dfile=source_name,
            doraise=True,
            invalidation_mode=py_compile.PycInvalidationMode.CHECKED_HASH,
        )


def build_archive(dest: Path, version: str) -> None:
    sources = read_sources()
    with tempfile.TemporaryDirectory() as tmp:
        stage = Path(tmp)
        compile_required(stage, sources)

        dest.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(dest, "w", zipfile.ZIP_DEFLATED) as archive:

            def write(arcname: str, data: bytes) -> None:
                info = zipfile.ZipInfo(arcname, date_time=ZIP_DATE_TIME)
                info.compress_type = zipfile.ZIP_DEFLATED
                info.external_attr = 0o644 << 16
                archive.writestr(info, data)

            for name, data in sources.items():
                write(name, data)
            for module in REQUIRED_MODULES:
                write(f"{module}.pyc", (stage / f"{module}.pyc").read_bytes())
            write("v.txt", version.encode("utf-8"))


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def check_archive(path: Path, sources: dict[str, bytes], version: str) -> str | None:
    if not path.is_file():
        return "missing"
    expected = sources.keys() | {f"{module}.pyc" for module in REQUIRED_MODULES} | {"v.txt"}
    try:
        with zipfile.ZipFile(path) as archive:
            names = archive.namelist()
            if len(names) != len(expected) or set(names) != expected:
                return "archive entries differ from sdk_pysrc"
            for name, data in sources.items():
                if archive.read(name) != data:
                    return f"{name} differs from sdk_pysrc"
            if archive.read("v.txt") != version.encode("utf-8"):
                return f"inner v.txt does not match __version__ ({version})"
            for module in REQUIRED_MODULES:
                source_name = f"{module}.py"
                pyc_name = f"{module}.pyc"
                pyc = archive.read(pyc_name)
                # PEP 552: magic, flags (0b11 = checked hash), then source hash.
                header = importlib.util.MAGIC_NUMBER + b"\x03\x00\x00\x00" + importlib.util.source_hash(sources[source_name])
                if not pyc.startswith(header):
                    return f"{pyc_name} does not match its source or Python 3.11"
                try:
                    code = marshal.loads(pyc[len(header):])
                except (EOFError, ValueError, TypeError):
                    return f"{pyc_name} has invalid bytecode"
                if not isinstance(code, CodeType) or code.co_filename != source_name:
                    return f"{pyc_name} has invalid module code"
    except (OSError, RuntimeError, zipfile.BadZipFile) as error:
        return f"unreadable archive: {error}"
    return None


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--out",
        type=Path,
        default=OUT_DIR,
        help="directory where sdk-<abi>.zip and v.txt are written",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="verify archives in --out match sdk_pysrc without writing",
    )
    args = parser.parse_args()

    if sys.version_info[:2] != REQUIRED_PYTHON:
        raise SystemExit(
            "This script must run on Python "
            f"{REQUIRED_PYTHON[0]}.{REQUIRED_PYTHON[1]} to match the embedded "
            f"Chaquopy interpreter (running {sys.version_info[0]}.{sys.version_info[1]}). "
            "Try: py -3.11 Tools/build-plugin-sdk-zip.py"
        )

    if not SRC.is_dir():
        raise SystemExit(f"Source tree not found: {SRC}")

    version = read_version()
    files = source_files()

    if args.check:
        sources = read_sources()
        for module in REQUIRED_MODULES:
            if f"{module}.py" not in sources:
                raise SystemExit(f"Required module missing from sdk_pysrc: {module}.py")
        failures = []
        for abi in ABIS:
            shipped = args.out / f"sdk-{abi}.zip"
            problem = check_archive(shipped, sources, version)
            if problem:
                failures.append(f"{shipped.name}: {problem}")
        v_txt = args.out / "v.txt"
        if not v_txt.exists() or v_txt.read_text(encoding="utf-8").strip() != version:
            failures.append(f"v.txt: does not match __version__ ({version})")
        if failures:
            print("SDK archives are stale:")
            for failure in failures:
                print(f"  - {failure}")
            print("Run: py -3.11 Tools/build-plugin-sdk-zip.py")
            return 1
        print(f"SDK archives are up to date (v{version}, {len(files)} modules).")
        return 0

    # The archives are byte-identical across ABIs (pure Python, no native code),
    # so build once and copy.
    primary = OUT_DIR / f"sdk-{ABIS[0]}.zip"
    build_archive(primary, version)
    for abi in ABIS[1:]:
        shutil.copyfile(primary, OUT_DIR / f"sdk-{abi}.zip")
    (OUT_DIR / "v.txt").write_text(version, encoding="utf-8")

    print(f"Built plugin SDK v{version} ({len(files)} modules)")
    for abi in ABIS:
        path = OUT_DIR / f"sdk-{abi}.zip"
        print(f"  {path.name}: {path.stat().st_size} bytes  sha256={sha256(path)[:16]}")
    print(f"  v.txt: {version}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
