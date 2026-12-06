param(
    [string]$SdkRoot = "F:\az4ddongx\tools\android-sdk",
    [string]$JdkHome = "C:\Program Files\Java\jdk-17",
    [switch]$SkipSign
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$build = Join-Path $root ("build-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
$dist = Join-Path $root "dist"
$bt = Join-Path $SdkRoot "build-tools/34.0.0"
$androidJar = Join-Path $SdkRoot "platforms\android-9\android.jar"
$aapt2 = Join-Path $bt "aapt2.exe"
$d8Jar = Join-Path $bt "lib/d8.jar"
$apksignerJar = Join-Path $bt "lib/apksigner.jar"
$zipalign = Join-Path $bt "zipalign.exe"
if (-not (Test-Path (Join-Path $JdkHome "bin\javac.exe"))) {
    $JdkHome = Split-Path -Parent (Split-Path -Parent (Get-Command javac).Source)
}
$javac = Join-Path $JdkHome "bin\javac.exe"
$java = Join-Path $JdkHome "bin\java.exe"
$keytool = Join-Path $JdkHome "bin\keytool.exe"

foreach ($p in @($aapt2, $androidJar, $d8Jar, $apksignerJar, $zipalign)) {
    if (-not (Test-Path $p)) {
        throw "Missing build tool: $p. Run sdkmanager first."
    }
}
New-Item -ItemType Directory -Force $build, $dist | Out-Null
New-Item -ItemType Directory -Force (Join-Path $build "res") | Out-Null
New-Item -ItemType Directory -Force (Join-Path $build "gen") | Out-Null
New-Item -ItemType Directory -Force (Join-Path $build "classes") | Out-Null
New-Item -ItemType Directory -Force (Join-Path $build "dex") | Out-Null

Write-Host "[1/6] aapt2 compile"
& $aapt2 compile --dir (Join-Path $root "res") -o (Join-Path $build "res")
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Host "[2/6] aapt2 link"
$linkArgs = @(
    "link",
    "-o", (Join-Path $build "base.apk"),
    "-I", $androidJar,
    "--manifest", (Join-Path $root "AndroidManifest.xml"),
    "--java", (Join-Path $build "gen"),
    "--min-sdk-version", "9",
    "--target-sdk-version", "23",
    "--version-code", "13",
    "--version-name", "1.4.6",
    "--auto-add-overlay"
)
Get-ChildItem (Join-Path $build "res") -Filter *.flat | ForEach-Object {
    $linkArgs += "-R"
    $linkArgs += $_.FullName
}
& $aapt2 @linkArgs
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Host "[3/6] javac"
$sources = @()
$sources += (Get-ChildItem (Join-Path $root "src") -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$sources += (Get-ChildItem (Join-Path $build "gen") -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$sources | Set-Content (Join-Path $build "sources.txt") -Encoding ASCII
$argFile = "@" + (Join-Path $build "sources.txt")
& $javac -source 8 -target 8 -encoding UTF-8 -bootclasspath $androidJar -d (Join-Path $build "classes") $argFile
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Host "[4/6] d8"
$classesJar = Join-Path $build "classes.jar"
& python (Join-Path $root "make_jar.py") (Join-Path $build "classes") $classesJar
if ($LASTEXITCODE -ne 0) { throw "jar failed" }
& $java -Xmx1024M -cp $d8Jar com.android.tools.r8.D8 --min-api 9 --lib $androidJar --output (Join-Path $build "dex") $classesJar
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Host "[5/6] package + align"
$unaligned = Join-Path $build "unaligned.apk"
Copy-Item (Join-Path $build "base.apk") $unaligned
& python (Join-Path $root "add_dex.py") $unaligned (Join-Path $build "dex\classes.dex")
if ($LASTEXITCODE -ne 0) { throw "adding classes.dex failed" }
$aligned = Join-Path $build "aligned.apk"
& $zipalign -f 4 $unaligned $aligned
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

if (-not $SkipSign) {
    Write-Host "[6/6] sign"
    $ks = Join-Path $root "debug.keystore"
    if (-not (Test-Path $ks)) {
        & $keytool -genkeypair -v -keystore $ks -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=US" | Out-Null
    }
    $apk = Join-Path $dist "OPB.apk"
    if (Test-Path $apk) { Remove-Item -Force $apk }
    & $java -jar $apksignerJar sign --ks $ks --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false --out $apk $aligned
    if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }
    & java -jar $apksignerJar verify --verbose $apk
    $f = Get-Item $apk
    Write-Host ("APK: {0} ({1:N0} bytes)" -f $f.FullName, $f.Length)
} else {
    Write-Host "Unsigned APK: $aligned"
}