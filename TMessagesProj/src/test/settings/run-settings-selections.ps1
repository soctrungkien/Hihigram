param(
    # A full JDK 21+; not a JRE. Omit to discover an existing local installation.
    [string]$JdkHome = ""
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "../../../..")).Path
$candidates = @($JdkHome)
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
    $roots = @(
        (Join-Path $env:USERPROFILE ".jdks"),
        (Join-Path $env:USERPROFILE ".gradle/jdks"),
        (Join-Path $env:ProgramFiles "Java"),
        (Join-Path $env:ProgramFiles "Eclipse Adoptium"),
        (Join-Path $env:ProgramFiles "Microsoft")
    )
    if ($env:GRADLE_USER_HOME) {
        $roots += Join-Path $env:GRADLE_USER_HOME "jdks"
    }
    foreach ($root in $roots) {
        if (Test-Path $root) {
            $candidates += Get-ChildItem $root -Filter javac.exe -Recurse -File |
                    ForEach-Object { Split-Path (Split-Path $_.FullName -Parent) -Parent }
        }
    }
}
$JdkHome = ""
foreach ($candidate in $candidates) {
    if (-not $candidate -or -not (Test-Path (Join-Path $candidate "bin/javac.exe")) -or
            -not (Test-Path (Join-Path $candidate "bin/java.exe"))) {
        continue
    }
    $version = & (Join-Path $candidate "bin/javac.exe") -version 2>&1
    if ($LASTEXITCODE -eq 0 -and "$version" -match 'javac (\d+)' -and [int]$Matches[1] -ge 21) {
        $JdkHome = $candidate
        break
    }
}
if (-not $JdkHome) {
    throw "A full JDK 21+ is required. Pass -JdkHome with its installation directory."
}
$javac = Join-Path $JdkHome "bin/javac.exe"
$java = Join-Path $JdkHome "bin/java.exe"

# Only temporary generated wrappers/classes are written outside src/test/settings.
$temp = Join-Path $env:LOCALAPPDATA ("Temp/opencode/settings-selections-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory $temp -Force | Out-Null
try {
    Write-Output "JDK: $JdkHome"
    $extractor = Join-Path $PSScriptRoot "ExtractSettingsSelections.java"
    & $javac --release 21 -encoding UTF-8 -proc:none -d $temp $extractor
    if ($LASTEXITCODE -ne 0) { throw "Settings extractor compilation failed." }
    $generated = Join-Path $temp "generated"
    & $java -cp $temp ExtractSettingsSelections (Join-Path $repo "TMessagesProj/src/main/java") $generated
    if ($LASTEXITCODE -ne 0) { throw "Production settings declaration extraction failed." }
    $sources = @(Get-ChildItem $generated -Filter *.java | Select-Object -ExpandProperty FullName)
    $sources += Join-Path $PSScriptRoot "SettingsSelectionStubs.java"
    $sources += Join-Path $PSScriptRoot "SettingsSelectionTest.java"
    & $javac --release 21 -encoding UTF-8 -proc:none -d $temp @sources
    if ($LASTEXITCODE -ne 0) { throw "Settings selection regression compilation failed." }
    & $java -ea -cp $temp settingsregression.SettingsSelectionTest
    if ($LASTEXITCODE -ne 0) { throw "Settings selection regressions failed." }
} finally {
    Remove-Item $temp -Recurse -Force
}
