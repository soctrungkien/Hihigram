param(
    # A full JDK (not a JRE). Omit if javac is on PATH or a standard JDK location is found.
    [string]$JdkHome = "",
    # Also fail if any of the separately reported historical rendering risks reappears.
    [switch]$StrictRisks
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "../../../..")).Path

if (-not $JdkHome) {
    $candidates = @($env:JDK_HOME, $env:JAVA_HOME)
    $compiler = Get-Command javac -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($compiler) {
        $candidates += Split-Path (Split-Path $compiler.Source -Parent) -Parent
    }
    $candidates += @(
        (Join-Path $env:ProgramFiles "Android/Android Studio/jbr"),
        (Join-Path $env:LOCALAPPDATA "Programs/Android Studio/jbr")
    )
    foreach ($root in @(
        (Join-Path $env:USERPROFILE ".jdks"),
        (Join-Path $env:USERPROFILE ".gradle/jdks"),
        (Join-Path $env:ProgramFiles "Java"),
        (Join-Path $env:ProgramFiles "Eclipse Adoptium"),
        (Join-Path $env:ProgramFiles "Microsoft")
    )) {
        if (Test-Path $root) {
            $candidates += Get-ChildItem $root -Directory | Select-Object -ExpandProperty FullName
        }
    }
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate "bin/javac.exe")) -and
                (Test-Path (Join-Path $candidate "bin/java.exe"))) {
            $JdkHome = $candidate
            break
        }
    }
}
if (-not $JdkHome) {
    throw "A full JDK is required. Pass -JdkHome with a directory containing bin/javac.exe and bin/java.exe."
}
$javac = Join-Path $JdkHome "bin/javac.exe"
$java = Join-Path $JdkHome "bin/java.exe"
if (-not (Test-Path $javac) -or -not (Test-Path $java)) {
    throw "JdkHome must contain bin/javac.exe and bin/java.exe."
}

# All generated production wrappers and .class files live outside the repository and are removed.
$temp = Join-Path $env:LOCALAPPDATA ("Temp/opencode/message-object-emoji-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory $temp | Out-Null
try {
    $source = Join-Path $repo "TMessagesProj/src/main/java/org/telegram/messenger/MessageObject.java"
    $extractor = Join-Path $PSScriptRoot "ExtractMessageObjectEmoji.java"
    $stubs = Join-Path $PSScriptRoot "EmojiRenderingStubs.java"
    $test = Join-Path $PSScriptRoot "MessageObjectEmojiRenderingTest.java"
    Write-Output "JDK: $JdkHome"
    & $javac -encoding UTF-8 -d $temp $extractor
    if ($LASTEXITCODE -ne 0) { throw "Emoji method extractor compilation failed." }
    & $java -cp $temp ExtractMessageObjectEmoji $source $temp
    if ($LASTEXITCODE -ne 0) { throw "Production emoji method extraction failed." }
    & $javac -encoding UTF-8 -d $temp (Join-Path $temp "MessageObject.java") $stubs $test
    if ($LASTEXITCODE -ne 0) { throw "Emoji rendering test compilation failed." }
    $testArgs = @()
    if ($StrictRisks) { $testArgs += "--strict-risks" }
    & $java -ea -cp $temp MessageObjectEmojiRenderingTest @testArgs
    if ($LASTEXITCODE -ne 0) { throw "Emoji rendering tests failed." }
} finally {
    Remove-Item $temp -Recurse -Force
}
