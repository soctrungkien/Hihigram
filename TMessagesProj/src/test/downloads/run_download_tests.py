#!/usr/bin/env python3
"""Run isolated manual-download call-site/guard tests; no Gradle or downloads."""
import argparse
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
JAVA = ROOT / 'TMessagesProj/src/main/java'
CHAT = 'org/telegram/ui/Cells/ChatMessageCell.java'
SHARED = 'org/telegram/ui/Cells/SharedDocumentCell.java'
EXTRACT = {
    CHAT: ('runManualDocumentDownload', 'didPressMiniButton', 'performMiniButtonAction',
           'didPressButton', 'performButtonAction', 'getMessageObject'),
    SHARED: ('downloadDocument',),
}
SUITES = {
    'org.telegram.ui.Cells.ManualDownloadIntegrationTest': 30,
    'xyz.nextalone.nagram.transfer.LargeDownloadGuardTest': 30,
}
# Mask comments and literals without changing character offsets or line endings. This is a
# deliberately small extractor for ordinary braced methods, not a whole-file Java parser.
NONCODE = re.compile(r'//[^\r\n]*|/\*.*?\*/|"""(?:\\.|(?!""").)*"""|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', re.DOTALL)


def mask_noncode(source):
    return NONCODE.sub(lambda match: re.sub(r'[^\r\n]', ' ', match.group()), source)


def extract_method(source, name):
    masked = mask_noncode(source)
    declaration = re.compile(
        r'^[ \t]*(?:(?:public|protected|private|static|final|synchronized)\s+)*'
        r'(?:void|MessageObject)\s+' + re.escape(name) + r'\s*\(', re.MULTILINE)
    found = []
    for match in declaration.finditer(masked):
        parens = 1
        cursor = match.end()
        while cursor < len(masked) and parens:
            parens += (masked[cursor] == '(') - (masked[cursor] == ')')
            cursor += 1
        while cursor < len(masked) and masked[cursor].isspace():
            cursor += 1
        if parens or cursor == len(masked) or masked[cursor] != '{':
            continue
        braces = 1
        end = cursor + 1
        while end < len(masked) and braces:
            braces += (masked[end] == '{') - (masked[end] == '}')
            end += 1
        if braces:
            raise SystemExit('Unclosed production method: ' + name)
        # Copy the exact original source slice, including its indentation and line endings.
        found.append(source[match.start():end])
    if len(found) != 1:
        raise SystemExit('Expected one production declaration for ' + name + ', found ' + str(len(found)))
    return found[0]


def generate_cells(destination):
    result = []
    for relative, names in EXTRACT.items():
        source = (JAVA / relative).read_bytes().decode('utf-8')
        methods = [extract_method(source, name) for name in names]
        template = (HERE / 'templates' / (Path(relative).name + '.in')).read_text(encoding='utf-8')
        marker = '/*__PRODUCTION_METHODS__*/'
        if template.count(marker) != 1:
            raise SystemExit('Expected one production-method marker in ' + relative)
        generated = destination / relative
        generated.parent.mkdir(parents=True, exist_ok=True)
        generated.write_bytes(template.replace(marker, '\n\n'.join(methods)).encode('utf-8'))
        result.append(generated)
        print('Extracted unchanged: ' + relative + ' [' + ', '.join(names) + ']', flush=True)
    return result


def check_row_wiring():
    # The huge outer screens are NOT compiled by this runner. Check only the explicit
    # unloaded/nonloading branch and its exact original account/priority/cache arguments.
    calls = {
        'org/telegram/ui/FilteredSearchView.java':
            'cell.downloadDocument(parentFragment, UserConfig.selectedAccount, document, FileLoader.PRIORITY_LOW, 0);',
        'org/telegram/ui/Components/SharedMediaLayout.java':
            'cell.downloadDocument(profileActivity, profileActivity.getCurrentAccount(), document, FileLoader.PRIORITY_LOW, 0);',
    }
    for relative, call in calls.items():
        source = (JAVA / relative).read_bytes().decode('utf-8')
        expected = 'else if (!cell.isLoading()) {' + call + '}'
        compact = re.sub(r'\s+', '', mask_noncode(source))
        if compact.count(re.sub(r'\s+', '', expected)) != 1:
            raise SystemExit('Unloaded/nonloading row wiring changed: ' + relative)
        print('Row wiring PASS (source-only): ' + relative, flush=True)


def find_jdk(explicit):
    exe = '.exe' if os.name == 'nt' else ''
    candidates = [Path(explicit).expanduser()] if explicit else []
    if not explicit:
        candidates += [Path(os.environ[key]) for key in ('JDK_HOME', 'JAVA_HOME') if os.environ.get(key)]
        compiler = shutil.which('javac')
        if compiler:
            candidates.append(Path(compiler).resolve().parents[1])
        roots = [Path.home() / '.jdks', Path.home() / '.gradle/jdks']
        if os.environ.get('GRADLE_USER_HOME'):
            roots.append(Path(os.environ['GRADLE_USER_HOME']) / 'jdks')
        if os.environ.get('ProgramFiles'):
            programs = Path(os.environ['ProgramFiles'])
            roots += [programs / 'Java', programs / 'Eclipse Adoptium', programs / 'Microsoft']
            candidates.append(programs / 'Android/Android Studio/jbr')
        for root in roots:
            if root.is_dir():
                candidates += [p.parent.parent for p in sorted(root.glob('**/bin/javac' + exe))]
    for candidate in candidates:
        javac, java = candidate / ('bin/javac' + exe), candidate / ('bin/java' + exe)
        if javac.is_file() and java.is_file():
            version = subprocess.run([str(javac), '-version'], capture_output=True, text=True)
            match = re.search(r'javac (\d+)', version.stdout + version.stderr)
            if version.returncode == 0 and match and int(match.group(1)) >= 17:
                return javac, java
    raise SystemExit('A full JDK 17+ is required: pass --jdk-home or set JDK_HOME/JAVA_HOME.')


def find_jar(explicit, cache, pattern, description):
    if explicit:
        path = Path(explicit).expanduser().resolve()
        if path.is_file():
            return path
    else:
        matches = sorted(cache.glob(pattern))
        if matches:
            return matches[0]
    raise SystemExit(description + ' not found. Supply its --*-jar path; this runner downloads nothing.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--jdk-home', help='Full JDK 17+; otherwise use JDK_HOME/JAVA_HOME, PATH or installed JDKs')
    parser.add_argument('--junit-jar', help='Existing JUnit 4.13.2 jar')
    parser.add_argument('--hamcrest-jar', help='Existing Hamcrest Core 1.3 jar')
    parser.add_argument('--gradle-cache', help='Existing modules-2/files-2.1 cache to search (read-only)')
    parser.add_argument('--temp-root', help='Parent for temporary compiler outputs, outside the checkout')
    args = parser.parse_args()
    javac, java = find_jdk(args.jdk_home)
    gradle_home = Path(os.environ.get('GRADLE_USER_HOME', str(Path.home() / '.gradle')))
    cache = Path(args.gradle_cache).expanduser().resolve() if args.gradle_cache else gradle_home / 'caches/modules-2/files-2.1'
    junit = find_jar(args.junit_jar, cache, 'junit/junit/4.13.2/*/junit-4.13.2.jar', 'JUnit 4.13.2')
    hamcrest = find_jar(args.hamcrest_jar, cache, 'org.hamcrest/hamcrest-core/1.3/*/hamcrest-core-1.3.jar', 'Hamcrest Core 1.3')
    if args.temp_root:
        temp_root = Path(args.temp_root).expanduser().resolve()
    elif os.environ.get('LOCALAPPDATA'):
        temp_root = Path(os.environ['LOCALAPPDATA']) / 'Temp/opencode'
    else:
        temp_root = Path(tempfile.gettempdir()) / 'opencode'
    temp_root = temp_root.resolve()
    if temp_root == ROOT or ROOT in temp_root.parents:
        raise SystemExit('Compiler output must be outside the checkout.')
    temp_root.mkdir(parents=True, exist_ok=True)
    tests = sorted((HERE / 'tests').rglob('*.java'))
    for suite, expected in SUITES.items():
        relative = suite.replace('.', '/') + '.java'
        source = (HERE / 'tests' / relative).read_text(encoding='utf-8')
        count = len(re.findall(r'@Test\b', mask_noncode(source)))
        if count != expected:
            raise SystemExit(suite + ': expected ' + str(expected) + ' tests, found ' + str(count))
        print(suite + ': ' + str(count) + ' tests', flush=True)
    check_row_wiring()
    print('JDK: ' + str(javac.parent.parent), flush=True)
    print('Real production guard + unchanged extracted cell methods; JVM stubs, NOT a full Android build.', flush=True)
    with tempfile.TemporaryDirectory(prefix='hihigram-downloads-', dir=temp_root) as directory:
        work = Path(directory)
        output = work / 'classes'
        output.mkdir()
        runtime_temp = work / 'tmp'
        runtime_temp.mkdir()
        extracted = generate_cells(work / 'generated')
        sources = [JAVA / 'xyz/nextalone/nagram/transfer/LargeDownloadGuard.java',
                   JAVA / 'xyz/nextalone/nagram/transfer/TransferFormat.java',
                   *extracted, *sorted((HERE / 'stubs').rglob('*.java')), *tests]
        cp = os.pathsep.join(map(str, [output, junit, hamcrest]))
        subprocess.run([str(javac), '--release', '17', '-encoding', 'UTF-8', '-proc:none', '-implicit:none',
                        '-d', str(output), '-cp', cp, *map(str, sources)], check=True)
        subprocess.run([str(java), '-Djava.io.tmpdir=' + str(runtime_temp), '-cp', cp,
                        'org.junit.runner.JUnitCore', *SUITES], check=True)
    print('PASS: 60 isolated JUnit tests (30 call-site + 30 guard snapshot); temporary outputs removed.', flush=True)


if __name__ == '__main__':
    main()
