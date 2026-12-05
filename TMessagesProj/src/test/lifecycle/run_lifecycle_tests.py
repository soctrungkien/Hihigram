#!/usr/bin/env python3
"""Run verbatim LaunchActivity lifecycle methods with isolated JVM stubs, not Gradle."""
import argparse
import hashlib
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
PRODUCTION = ROOT / 'TMessagesProj/src/main/java/org/telegram/ui/LaunchActivity.java'
BASE_FRAGMENT = PRODUCTION.parent / 'ActionBar/BaseFragment.java'
DECLARATIONS = (
    '    public static boolean isHihigramActiveFragment(BaseFragment fragment) {',
    '    private static boolean hihigramHasCoveringModal(BaseFragment fragment) {',
)


def extract_method(source, declaration):
    """Return the exact declaration/body slice; braces in comments/literals are not code."""
    matches = list(re.finditer(r'(?m)^' + re.escape(declaration), source))
    if len(matches) != 1:
        raise SystemExit('Expected one unchanged production signature: ' + declaration.strip())
    start = matches[0].start()
    opening = matches[0].end() - 1
    depth = 0
    state = 'code'
    i = opening
    while i < len(source):
        char = source[i]
        next_char = source[i + 1] if i + 1 < len(source) else ''
        if state in ('string', 'character'):
            if char == '\\':
                i += 1
            elif char == ('"' if state == 'string' else "'"):
                state = 'code'
        elif state == 'line-comment':
            if char in '\r\n':
                state = 'code'
        elif state == 'block-comment':
            if char == '*' and next_char == '/':
                state = 'code'
                i += 1
        elif source.startswith('"""', i):
            # Fail closed rather than mis-extract a newly added Java text block.
            raise SystemExit('Text block added to production gate; update the extractor.')
        elif char == '"':
            state = 'string'
        elif char == "'":
            state = 'character'
        elif char == '/' and next_char in ('/', '*'):
            state = 'line-comment' if next_char == '/' else 'block-comment'
            i += 1
        elif char == '{':
            depth += 1
        elif char == '}':
            depth -= 1
            if depth == 0:
                return source[start:i + 1].encode('utf-8')
        i += 1
    raise SystemExit('Unterminated production method: ' + declaration.strip())


def find_jdk(explicit):
    exe = '.exe' if os.name == 'nt' else ''
    candidates = [Path(explicit).expanduser()] if explicit else []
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
        if os.environ.get('LOCALAPPDATA'):
            candidates.append(Path(os.environ['LOCALAPPDATA']) / 'Programs/Android Studio/jbr')
        for root in roots:
            if root.is_dir():
                candidates += [path.parent.parent for path in sorted(root.glob('**/bin/javac' + exe))]
    for candidate in candidates:
        javac = candidate / ('bin/javac' + exe)
        java = candidate / ('bin/java' + exe)
        if javac.is_file() and java.is_file():
            version = subprocess.run([str(javac), '-version'], capture_output=True, text=True)
            match = re.search(r'javac (\d+)', version.stdout + version.stderr)
            if version.returncode == 0 and match and int(match.group(1)) >= 17:
                return javac, java
    raise SystemExit('A full JDK 17+ is required; use --jdk-home or JDK_HOME/JAVA_HOME. Nothing is downloaded.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jdk-home', help='Existing full JDK 17+, not a JRE')
    parser.add_argument('--temp-root', help='Temporary output parent outside the checkout')
    args = parser.parse_args()
    javac, java = find_jdk(args.jdk_home)
    source_bytes = PRODUCTION.read_bytes()
    methods = [extract_method(source_bytes.decode('utf-8'), declaration) for declaration in DECLARATIONS]
    # Keep the accessibility regression visible even though other BaseFragment APIs are doubles.
    if len(re.findall(rb'(?m)^    public boolean isFinishing\(\)\s*\{', BASE_FRAGMENT.read_bytes())) != 1:
        raise SystemExit('BaseFragment.isFinishing() must remain public for the cross-package gate calls.')
    template = (HERE / 'LaunchActivity.java.template').read_bytes()
    marker = b'@@PRODUCTION_METHODS@@'
    if template.count(marker) != 1:
        raise SystemExit('Expected one extraction marker in the test host template.')
    generated = template.replace(marker, b'\n\n'.join(methods))
    if any(generated.count(method) != 1 for method in methods):
        raise SystemExit('Production method extraction was not preserved verbatim.')
    if args.temp_root:
        temp_root = Path(args.temp_root).expanduser().resolve()
    elif os.environ.get('LOCALAPPDATA'):
        temp_root = Path(os.environ['LOCALAPPDATA']) / 'Temp/opencode'
    else:
        temp_root = Path(tempfile.gettempdir()) / 'opencode'
    temp_root = temp_root.resolve()
    if temp_root == ROOT or ROOT in temp_root.parents:
        raise SystemExit('Generated source and compiler output must be outside the checkout.')
    temp_root.mkdir(parents=True, exist_ok=True)
    print('JDK:', javac.parent.parent, flush=True)
    print('Working-tree LaunchActivity.java SHA-256:', hashlib.sha256(source_bytes).hexdigest(), flush=True)
    for declaration, method in zip(DECLARATIONS, methods):
        name = declaration.split('boolean ', 1)[1].split('(', 1)[0]
        print('Verbatim ' + name + ' SHA-256: ' + hashlib.sha256(method).hexdigest(), flush=True)
    print('BaseFragment.isFinishing public-access contract: PASS', flush=True)
    print('Plain-JVM control-flow regression with stubs; NOT Android/runtime/full-build validation.', flush=True)
    with tempfile.TemporaryDirectory(prefix='hihigram-lifecycle-', dir=temp_root) as directory:
        source_root = Path(directory) / 'src'
        extracted = source_root / 'org/telegram/ui/LaunchActivity.java'
        extracted.parent.mkdir(parents=True)
        extracted.write_bytes(generated)
        classes = Path(directory) / 'classes'
        classes.mkdir()
        sources = [extracted, HERE / 'LaunchActivityLifecycleTest.java', *sorted((HERE / 'stubs').rglob('*.java'))]
        subprocess.run([str(javac), '--release', '17', '-encoding', 'UTF-8', '-proc:none',
                        '-classpath', str(classes), '-sourcepath', str(source_root), '-implicit:none',
                        '-d', str(classes), *map(str, sources)], check=True)
        subprocess.run([str(java), '-ea', '-cp', str(classes),
                        'org.telegram.ui.LaunchActivityLifecycleTest'], check=True)
        if PRODUCTION.read_bytes() != source_bytes:
            raise SystemExit('Production source changed during the run; rerun against settled source.')
    print('Temporary generated sources and classes removed; no Gradle or downloads.', flush=True)


if __name__ == '__main__':
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
