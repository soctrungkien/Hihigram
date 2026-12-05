param(
    # Full JDK 17+; discovery also checks JDK_HOME, JAVA_HOME, PATH and common cached installs.
    [string]$JdkHome = ""
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "../../../..")).Path

function Get-JdkMajor([string]$directory) {
    if (-not $directory) { return 0 }
    $compiler = Join-Path $directory "bin/javac.exe"
    $runtime = Join-Path $directory "bin/java.exe"
    if (-not (Test-Path -LiteralPath $compiler) -or -not (Test-Path -LiteralPath $runtime)) { return 0 }
    # Some JDK versions report their version on stderr; avoid native stderr handling differences.
    $version = (& $compiler --version 2>&1 | Out-String)
    if ($LASTEXITCODE -eq 0 -and $version -match 'javac\s+(\d+)') {
        return [int]$Matches[1]
    }
    return 0
}

if (-not $JdkHome) {
    $candidates = @($env:JDK_HOME, $env:JAVA_HOME)
    $compiler = Get-Command javac -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($compiler) {
        $candidates += Split-Path (Split-Path $compiler.Source -Parent) -Parent
    }
    if ($env:ProgramFiles) {
        $candidates += Join-Path $env:ProgramFiles "Android/Android Studio/jbr"
    }
    if ($env:LOCALAPPDATA) {
        $candidates += Join-Path $env:LOCALAPPDATA "Programs/Android Studio/jbr"
    }
    $roots = @()
    if ($env:USERPROFILE) {
        $roots += Join-Path $env:USERPROFILE ".jdks"
        $roots += Join-Path $env:USERPROFILE ".gradle/jdks"
    }
    if ($env:ProgramFiles) {
        $roots += Join-Path $env:ProgramFiles "Java"
        $roots += Join-Path $env:ProgramFiles "Eclipse Adoptium"
        $roots += Join-Path $env:ProgramFiles "Microsoft"
    }
    foreach ($root in $roots) {
        if (Test-Path -LiteralPath $root) {
            $candidates += Get-ChildItem -LiteralPath $root -Directory | Sort-Object Name |
                Select-Object -ExpandProperty FullName
        }
    }
    foreach ($candidate in $candidates) {
        if ((Get-JdkMajor $candidate) -ge 17) {
            $JdkHome = $candidate
            break
        }
    }
}
if ((Get-JdkMajor $JdkHome) -lt 17) {
    throw "A full JDK 17+ is required. Pass -JdkHome with a directory containing bin/javac.exe and bin/java.exe."
}
$javac = Join-Path $JdkHome "bin/javac.exe"
$java = Join-Path $JdkHome "bin/java.exe"
if (-not $env:LOCALAPPDATA) { throw "LOCALAPPDATA must identify a writable Windows user directory." }

# Fresh, isolated output; no Gradle, downloads, existing build outputs, or checkout modifications.
$temp = Join-Path $env:LOCALAPPDATA ("Temp/opencode/autoread-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory -Path $temp | Out-Null
try {
    $source = Join-Path $repo "TMessagesProj/src/main/java/tw/nekomimi/nekogram/helpers/HihigramAutoRead.java"
    $sourceRoot = Join-Path $temp "src"
    $snapshot = Join-Path $sourceRoot "tw/nekomimi/nekogram/helpers/HihigramAutoRead.java"
    $classes = Join-Path $temp "classes"
    New-Item -ItemType Directory -Path (Split-Path $snapshot -Parent), $classes | Out-Null
    # Extract the ENTIRE class byte-for-byte, including package/imports/private methods; no policy copy.
    Copy-Item -LiteralPath $source -Destination $snapshot
    $sourceHash = (Get-FileHash -LiteralPath $snapshot -Algorithm SHA256).Hash
    if ($sourceHash -ne (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash) {
        throw "Production helper changed while taking the snapshot; rerun against a stable source."
    }
    Write-Output "JDK: $JdkHome"
    Write-Output "Whole production HihigramAutoRead.java SHA-256: $sourceHash"
    $chatSource = Join-Path $repo "TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java"
    $chatSnapshot = Join-Path $temp "ChatActivity.production.java"
    Copy-Item -LiteralPath $chatSource -Destination $chatSnapshot
    $chatHash = (Get-FileHash -LiteralPath $chatSnapshot -Algorithm SHA256).Hash
    if ($chatHash -ne (Get-FileHash -LiteralPath $chatSource -Algorithm SHA256).Hash) {
        throw "ChatActivity changed while taking the snapshot; rerun against stable source."
    }
    $extractorClasses = Join-Path $temp "extractor-classes"
    New-Item -ItemType Directory -Path $extractorClasses | Out-Null
    & $javac --release 17 -encoding UTF-8 -d $extractorClasses (Join-Path $PSScriptRoot "ExtractChatAutoRead.java")
    if ($LASTEXITCODE -ne 0) { throw "ChatActivity extractor compilation failed." }
    & $java -cp $extractorClasses ExtractChatAutoRead $chatSnapshot $sourceRoot
    if ($LASTEXITCODE -ne 0) { throw "Unchanged ChatActivity method extraction failed." }
    $sources = @($snapshot, (Join-Path $PSScriptRoot "AutoReadHelperTest.java"),
        (Join-Path $PSScriptRoot "AutoReadLifecycleTest.java"),
        (Join-Path $sourceRoot "org/telegram/ui/ExtractedChatAutoRead.java"))
    $sources += Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot "stubs") -Recurse -Filter "*.java" |
        Sort-Object FullName | Select-Object -ExpandProperty FullName
    # Explicit sources and an empty output classpath prevent using parent/Gradle compiled classes.
    & $javac --release 17 -encoding UTF-8 -classpath $classes -sourcepath $sourceRoot -implicit:none -d $classes @sources
    if ($LASTEXITCODE -ne 0) { throw "Auto-read regression compilation failed." }
    & $java -ea -cp $classes AutoReadHelperTest
    if ($LASTEXITCODE -ne 0) { throw "Actual-helper regression checks failed." }
    & $java -ea -cp $classes AutoReadLifecycleTest
    if ($LASTEXITCODE -ne 0) { throw "Extracted ChatActivity lifecycle checks failed." }
    if ($sourceHash -ne (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash -or
        $chatHash -ne (Get-FileHash -LiteralPath $chatSource -Algorithm SHA256).Hash) {
        throw "Production helper or ChatActivity changed during this run; rerun against stable source."
    }
} finally {
    Remove-Item -LiteralPath $temp -Recurse -Force
}
