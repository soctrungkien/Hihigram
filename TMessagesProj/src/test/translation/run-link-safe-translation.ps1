param(
    # Directory containing kotlin-compiler-embeddable, kotlin-stdlib and their dependencies.
    # A cached Gradle distribution is sufficient; this script never invokes Gradle.
    [string]$KotlinLib = "",
    # Optionally use already compiled Telegram Java classes to test the entity adapter as well.
    [string]$TelegramClasses = "",
    # Optional compile-only check for the Android editor span adapter (not an Android runtime test).
    [string]$AndroidJar = ""
)

$ErrorActionPreference = "Stop"
$repo = (Resolve-Path (Join-Path $PSScriptRoot "../../../..")).Path
if (-not $KotlinLib) {
    $distributions = Join-Path $env:USERPROFILE ".gradle/wrapper/dists"
    $compiler = Get-ChildItem $distributions -Recurse -Filter "kotlin-compiler-embeddable-*.jar" |
        Where-Object { $_.Name -notmatch "-min\.jar$" } |
        Sort-Object Name -Descending |
        Select-Object -First 1
    if (-not $compiler) { throw "Pass -KotlinLib with a Kotlin compiler library directory." }
    $KotlinLib = $compiler.DirectoryName
}
$stdlib = Get-ChildItem $KotlinLib -Filter "kotlin-stdlib-*.jar" | Select-Object -First 1
$annotations = Get-ChildItem $KotlinLib -Filter "annotations-*.jar" | Select-Object -First 1
if (-not $stdlib -or -not $annotations) { throw "KotlinLib must contain kotlin-stdlib and annotations jars." }
$temp = Join-Path $env:LOCALAPPDATA ("Temp/opencode/link-safe-translation-" + [guid]::NewGuid().ToString("N"))
New-Item -ItemType Directory $temp | Out-Null
try {
    $source = Join-Path $repo "TMessagesProj/src/main/java/tw/nekomimi/nekogram/translate/LinkSafeTranslation.kt"
    $test = Join-Path $repo "TMessagesProj/src/test/java/tw/nekomimi/nekogram/translate/LinkSafeTranslationTest.kt"
    $sources = @($source, $test)
    $classpath = "$($stdlib.FullName);$($annotations.FullName)"
    if ($TelegramClasses) {
        $classpath += ";$temp;$TelegramClasses"
        $javac = Get-Command javac -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
        if (-not $javac) {
            $javac = Get-ChildItem (Join-Path $env:USERPROFILE ".gradle/jdks/*/bin/javac.exe") |
                Select-Object -First 1 -ExpandProperty FullName
        }
        if (-not $javac) { throw "Entity tests require javac on PATH or a cached Gradle JDK." }
        # Real Telegram entities and serialization, with only Android logging replaced by fail-fast
        # test seams. These stubs are outside Android source sets and never enter the application.
        $javaSources = @(Get-ChildItem (Join-Path $PSScriptRoot "stubs") -Recurse -Filter "*.java" |
            Select-Object -ExpandProperty FullName)
        foreach ($supportSource in @("org/telegram/tgnet/SerializedData", "me/vkryl/core/BitwiseUtils")) {
            if (-not (Test-Path (Join-Path $TelegramClasses "$supportSource.class"))) {
                $javaSources += Join-Path $repo "TMessagesProj/src/main/java/$supportSource.java"
            }
        }
        & $javac --release 17 -classpath $classpath -d $temp @javaSources
        if ($LASTEXITCODE -ne 0) { throw "Entity test support compilation failed." }
        $sources += Join-Path $repo "TMessagesProj/src/main/java/tw/nekomimi/nekogram/translate/LinkSafeEntities.kt"
        $sources += Join-Path $repo "TMessagesProj/src/test/java/tw/nekomimi/nekogram/translate/LinkSafeEntitiesTest.kt"
        if ($AndroidJar) {
            $classpath += ";$AndroidJar"
            $sources += Join-Path $repo "TMessagesProj/src/main/java/tw/nekomimi/nekogram/translate/TranslationInput.kt"
            $sources += Join-Path $repo "TMessagesProj/src/main/java/tw/nekomimi/nekogram/translate/InputTranslationSnapshot.kt"
            # K2 reads real Java signatures even when an existing Java build omitted these classes.
            # It does not compile these Java files or their Android dependencies into the test run.
            $sources += @(
                "org/telegram/ui/Components/FormattedDateSpan.java",
                "org/telegram/ui/Components/TextStyleSpan.java",
                "org/telegram/ui/Components/URLSpanReplacement.java",
                "org/telegram/ui/Components/QuoteSpan.java",
                "org/telegram/ui/Components/AnimatedEmojiSpan.java",
                "org/telegram/utils/code/highlight/CodeHighlighting.java"
            ) | ForEach-Object { Join-Path $repo "TMessagesProj/src/main/java/$_" }
        }
    } elseif ($AndroidJar) {
        throw "-AndroidJar also requires -TelegramClasses."
    }
    & java -cp "$KotlinLib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler `
        -no-stdlib -no-reflect -classpath $classpath -d $temp @sources
    if ($LASTEXITCODE -ne 0) { throw "Kotlin test compilation failed." }
    & java -cp "$temp;$($stdlib.FullName)" tw.nekomimi.nekogram.translate.LinkSafeTranslationTest
    if ($LASTEXITCODE -ne 0) { throw "Link-safe translation tests failed." }
    if ($TelegramClasses) {
        & java -cp "$temp;$classpath" tw.nekomimi.nekogram.translate.LinkSafeEntitiesTest
        if ($LASTEXITCODE -ne 0) { throw "Link-safe entity tests failed." }
    }
} finally {
    Remove-Item $temp -Recurse -Force
}
