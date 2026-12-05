#!/usr/bin/env python3
"""Compile whole working-tree notification helpers against isolated API doubles; no Gradle."""

import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile


ROOT = Path(__file__).resolve().parent
HELPERS = ROOT.parents[1] / "main/java/org/telegram/messenger/hihigram"


def executable(name, java_home):
    if java_home:
        candidate = java_home / "bin" / (name + (".exe" if os.name == "nt" else ""))
        return str(candidate) if candidate.is_file() else None
    return shutil.which(name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, help="JDK/JRE directory; otherwise JAVA_HOME or PATH")
    parser.add_argument("--ecj-jar", type=Path, help="Existing Eclipse compiler JAR (tested: 3.40.0); no download")
    args = parser.parse_args()
    java_home = args.java_home or (Path(os.environ["JAVA_HOME"]) if os.environ.get("JAVA_HOME") else None)
    java = executable("java", java_home)
    javac = executable("javac", java_home)
    if not java:
        parser.error("Java 17+ is required; use --java-home, JAVA_HOME or PATH")
    ecj = args.ecj_jar.resolve() if args.ecj_jar else None
    if ecj and not ecj.is_file():
        parser.error("--ecj-jar must point to an existing compiler JAR")
    if not ecj and not javac:
        parser.error("A JDK 17+ with javac is required, or pass --ecj-jar with a Java 17+ runtime")

    # Windows uses the approved OpenCode temp area. Other platforms use their normal temp directory.
    temp_parent = None
    if os.name == "nt" and os.environ.get("LOCALAPPDATA"):
        temp_parent = Path(os.environ["LOCALAPPDATA"]) / "Temp/opencode"
        temp_parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="notifications-", dir=temp_parent) as directory:
        work = Path(directory)
        source_root = work / "src"
        classes = work / "classes"
        classes.mkdir()
        snapshots = []
        print("Compiler: " + ("ECJ " + str(ecj) if ecj else str(javac)), flush=True)
        for name in ("HihigramNotificationRules.java", "KeywordReminders.java"):
            original = HELPERS / name
            data = original.read_bytes()
            snapshot = source_root / "org/telegram/messenger/hihigram" / name
            snapshot.parent.mkdir(parents=True, exist_ok=True)
            snapshot.write_bytes(data)
            digest = hashlib.sha256(data).hexdigest()
            if snapshot.read_bytes() != data or original.read_bytes() != data:
                raise RuntimeError("Production helper changed during snapshot; rerun: " + str(original))
            print("Whole production " + name + " SHA-256: " + digest, flush=True)
            snapshots.append(snapshot)

        sources = snapshots + [ROOT / "NotificationBehaviorTest.java"] + sorted((ROOT / "stubs").rglob("*.java"))
        argfile = work / "sources.args"
        argfile.write_text("\n".join('"' + path.as_posix() + '"' for path in sources), encoding="utf-8")
        # Explicit source files and an empty classpath/sourcepath exclude Android SDK and parent build outputs.
        compiler = [java, "-jar", str(ecj), "-17", "-warn:none"] if ecj else [javac, "--release", "17", "-implicit:none"]
        subprocess.run(compiler + ["-encoding", "UTF-8", "-classpath", str(classes), "-sourcepath", str(source_root),
                                   "-d", str(classes), "@" + str(argfile)], check=True)
        subprocess.run([java, "-ea", "-cp", str(classes), "org.telegram.messenger.hihigram.NotificationBehaviorTest"], check=True)


if __name__ == "__main__":
    main()
