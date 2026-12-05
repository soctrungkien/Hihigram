#!/usr/bin/env python3
"""Compile working-tree transfer helpers with isolated JVM stubs; never invokes Gradle."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
HELPERS = ROOT / 'TMessagesProj/src/main/java/xyz/nextalone/nagram/transfer'
SUITES = {
    'tracker': ('DownloadProgressTrackerTest', ['DownloadProgressTracker.java', 'TransferFormat.java']),
    'sampler': ('AppPerformanceSamplerTest', ['AppPerformanceSampler.java']),
    'guard': ('LargeDownloadGuardTest', ['LargeDownloadGuard.java', 'TransferFormat.java']),
    'hud': ('DownloadSpeedHudTest', ['DownloadSpeedHud.java', 'DownloadProgressTracker.java', 'TransferFormat.java']),
}


def find_jdk(explicit):
    exe = '.exe' if os.name == 'nt' else ''
    candidates = [Path(explicit)] if explicit else []
    if not explicit:
        candidates += [Path(os.environ[key]) for key in ('JDK_HOME', 'JAVA_HOME') if os.environ.get(key)]
        compiler = shutil.which('javac')
        if compiler:
            candidates.append(Path(compiler).resolve().parents[1])
        home = Path.home()
        roots = [home / '.jdks', home / '.gradle/jdks']
        if os.environ.get('GRADLE_USER_HOME'):
            roots.append(Path(os.environ['GRADLE_USER_HOME']) / 'jdks')
        if os.environ.get('ProgramFiles'):
            programs = Path(os.environ['ProgramFiles'])
            roots += [programs / 'Java', programs / 'Eclipse Adoptium', programs / 'Microsoft']
            candidates.append(programs / 'Android/Android Studio/jbr')
        for base in roots:
            if base.is_dir():
                candidates += [p.parent.parent for p in sorted(base.glob('**/bin/javac' + exe))]
    for candidate in candidates:
        javac, java = candidate / ('bin/javac' + exe), candidate / ('bin/java' + exe)
        if javac.is_file() and java.is_file():
            result = subprocess.run([str(javac), '-version'], capture_output=True, text=True)
            match = re.search(r'javac (\d+)', result.stdout + result.stderr)
            if result.returncode == 0 and match and int(match.group(1)) >= 17:
                return javac, java
    raise SystemExit('A full JDK 17+ is required: pass --jdk-home or set JDK_HOME/JAVA_HOME.')


def find_jar(explicit, cache, pattern, description):
    if explicit:
        result = Path(explicit).expanduser().resolve()
        if result.is_file():
            return result
    else:
        matches = sorted(cache.glob(pattern))
        if matches:
            return matches[0]
    raise SystemExit(description + ' not found. Supply its --*-jar path; this runner downloads nothing.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--suite', choices=['all', *SUITES], default='all')
    parser.add_argument('--jdk-home')
    parser.add_argument('--junit-jar', help='JUnit 4.13.2 jar')
    parser.add_argument('--hamcrest-jar', help='Hamcrest Core 1.3 jar')
    parser.add_argument('--gradle-cache', help='Existing modules-2/files-2.1 directory (read-only)')
    parser.add_argument('--temp-root', help='Parent for temporary compiler outputs, never the checkout')
    args = parser.parse_args()
    javac, java = find_jdk(args.jdk_home)
    gradle_home = Path(os.environ.get('GRADLE_USER_HOME', str(Path.home() / '.gradle')))
    cache = Path(args.gradle_cache) if args.gradle_cache else gradle_home / 'caches/modules-2/files-2.1'
    junit = find_jar(args.junit_jar, cache, 'junit/junit/4.13.2/*/junit-4.13.2.jar', 'JUnit 4.13.2')
    hamcrest = find_jar(args.hamcrest_jar, cache, 'org.hamcrest/hamcrest-core/1.3/*/hamcrest-core-1.3.jar', 'Hamcrest Core 1.3')
    if args.temp_root:
        temp_root = Path(args.temp_root).resolve()
    elif os.environ.get('LOCALAPPDATA'):
        temp_root = Path(os.environ['LOCALAPPDATA']) / 'Temp/opencode'
    else:
        temp_root = Path(tempfile.gettempdir()) / 'opencode'
    if temp_root == ROOT or ROOT in temp_root.parents:
        raise SystemExit('Compiler output must be outside the checkout.')
    temp_root.mkdir(parents=True, exist_ok=True)
    chosen = list(SUITES) if args.suite == 'all' else [args.suite]
    print('JDK:', javac.parent.parent, flush=True)
    print('Working-tree production classes + JVM stubs (NOT Android/runtime/full-build validation)', flush=True)
    total = 0
    with tempfile.TemporaryDirectory(prefix='hihigram-transfer-', dir=temp_root) as directory:
        for suite in chosen:
            test_class, helpers = SUITES[suite]
            sources = sorted((HERE / suite).glob('**/*.java'))
            tests = sum(len(re.findall(r'@Test\b', p.read_text(encoding='utf-8'))) for p in sources)
            output = Path(directory) / suite
            output.mkdir()
            cp = os.pathsep.join(map(str, [output, junit, hamcrest]))
            print('\n' + suite + ': ' + str(tests) + ' tests', flush=True)
            subprocess.run([str(javac), '--release', '17', '-encoding', 'UTF-8', '-proc:none',
                            '-d', str(output), '-cp', cp,
                            *map(str, [HELPERS / name for name in helpers]), *map(str, sources)], check=True)
            subprocess.run([str(java), '-cp', cp, 'org.junit.runner.JUnitCore',
                            'xyz.nextalone.nagram.transfer.' + test_class], check=True)
            total += tests
    print('\nPASS: ' + str(total) + ' isolated JUnit tests; temporary outputs removed.', flush=True)


if __name__ == '__main__':
    main()
