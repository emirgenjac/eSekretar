# Pakuje JAR + libs i Windows app-image (jpackage) u target/*.zip.
# Pretpostavlja da je `mvn package` (ili verify) vec prosao.
# APP_VERSION mora biti brojcana (npr. 0.1.0), bez prefiksa v.

$ErrorActionPreference = "Stop"

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$javaHome = $env:JAVA_HOME
if (-not $javaHome) {
    $jpackageCmd = Get-Command jpackage -ErrorAction SilentlyContinue
    if (-not $jpackageCmd) {
        throw "jpackage nije na PATH. Treba JDK 25, ne JRE."
    }
    $javaHome = Split-Path (Split-Path $jpackageCmd.Source)
}
$jmods = Join-Path $javaHome "jmods"
if (-not (Test-Path $jmods)) {
    throw "JDK nema folder jmods ($jmods). jpackage ne moze ugraditi Javu. Instaliraj puni Temurin JDK (ne JRE). Na GitHub Actions setup-java ga donosi."
}
$version = if ($env:APP_VERSION) { $env:APP_VERSION } else { "0.1.0" }
if ($version -notmatch '^\d+(\.\d+){0,2}$') {
    throw "APP_VERSION mora biti 0.1 ili 0.1.0, dobijeno: $version"
}

$mainJar = Get-ChildItem -Path "target" -Filter "esekretar-*.jar" |
    Where-Object { $_.Name -notmatch "sources|javadoc|original" } |
    Select-Object -First 1
if (-not $mainJar) {
    throw "Nema target/esekretar-*.jar. Pokreni mvn package."
}

$appIn = Join-Path $root "target/jpackage-input"
$javafx = Join-Path $root "target/javafx-lib"
$dest = Join-Path $root "target/jpackage"
Remove-Item $appIn, $javafx, $dest -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $appIn, $javafx | Out-Null

Copy-Item $mainJar.FullName $appIn
Get-ChildItem -Path "target/libs/*.jar" | ForEach-Object {
    if ($_.Name -like "javafx-*-win.jar") {
        Copy-Item $_.FullName $javafx
    } elseif ($_.Name -like "javafx-*") {
        # prazan jar bez nativnih biblioteka; win klasifikator je na module path
    } else {
        Copy-Item $_.FullName $appIn
    }
}

& jpackage `
    --type app-image `
    --name eSekretar `
    --dest $dest `
    --input $appIn `
    --module-path $javafx `
    --add-modules javafx.controls,javafx.fxml `
    --main-jar $mainJar.Name `
    --main-class ba.sczenica.esekretar.Launcher `
    --app-version $version
if ($LASTEXITCODE -ne 0) {
    throw "jpackage nije uspio (exit $LASTEXITCODE)"
}

$image = Join-Path $dest "eSekretar"
$javaExe = Join-Path $image "runtime\bin\java.exe"
if (-not (Test-Path $javaExe)) {
    throw "jpackage nije ugradio Javu ($javaExe)."
}

$winZip = Join-Path $root "target/esekretar-windows.zip"
$jarZip = Join-Path $root "target/esekretar-jar-libs.zip"
Remove-Item $winZip, $jarZip -Force -ErrorAction SilentlyContinue
Compress-Archive -Path $image -DestinationPath $winZip

$staging = Join-Path $root "target/jar-libs"
Remove-Item $staging -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path (Join-Path $staging "libs") | Out-Null
Copy-Item $mainJar.FullName $staging
Copy-Item "target/libs/*" (Join-Path $staging "libs")
Compress-Archive -Path (Join-Path $staging "*") -DestinationPath $jarZip

Write-Host "Napravljeno: $winZip"
Write-Host "Napravljeno: $jarZip"
