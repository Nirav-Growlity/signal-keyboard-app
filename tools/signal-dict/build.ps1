# Signal Keyboard: compiles MakeDict (FUTO's makedict encoder + a small CLI) into tools\signal-dict\out
# and optionally runs it. Needs only the JDK.
#   .\tools\signal-dict\build.ps1
#   .\tools\signal-dict\build.ps1 -Run out.dict en "English + my words" dictionaries\en_wordlist.combined.gz my_words.combined
param([switch]$Run, [Parameter(ValueFromRemainingArguments = $true)][string[]]$RunArgs)
$ErrorActionPreference = "Continue"   # javac/java write warnings to stderr
$root = Resolve-Path "$PSScriptRoot\..\.."
$java = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "D:\android\jdk17" }
$gradleHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } else { "D:\android\gradle-home" }
$out = "$PSScriptRoot\out"
New-Item -ItemType Directory -Force $out | Out-Null

# javax.annotation.Nonnull etc. (compile time only), taken from the Gradle cache
$jsr305 = Get-ChildItem "$gradleHome\caches\modules-2\files-2.1\com.google.code.findbugs\jsr305" -Recurse -Filter "jsr305-*.jar" |
    Where-Object { $_.Name -notmatch "sources" } | Select-Object -First 1
if (-not $jsr305) { throw "jsr305 jar not found in the Gradle cache; build the app once first" }

# stubs first: they shadow BinaryDictionary/Dictionary so the JNI/Android classes aren't pulled in
$sourcepath = @(
    "$PSScriptRoot\stubs", "$root\java\src", "$root\common\src", "$root\tests\src", "$root\tools\dicttool\compat"
) -join ";"
& "$java\bin\javac.exe" -nowarn -encoding UTF-8 -proc:none -implicit:class -d $out `
    -cp $jsr305.FullName -sourcepath $sourcepath "$PSScriptRoot\MakeDict.java"
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

if ($Run) {
    & "$java\bin\java.exe" -Xmx2g -cp $out MakeDict @RunArgs
    if ($LASTEXITCODE -ne 0) { throw "MakeDict failed" }
}
