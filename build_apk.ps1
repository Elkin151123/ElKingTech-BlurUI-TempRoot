$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$androidJar = "$sdk\platforms\android-34\android.jar"
$bt = "$sdk\build-tools\36.0.0"

$jbrBin = "C:\Program Files\Android\Android Studio\jbr\bin"
$javac = if (Test-Path "$jbrBin\javac.exe") { "$jbrBin\javac.exe" } else { "javac" }
$jarExe = if (Test-Path "$jbrBin\jar.exe") { "$jbrBin\jar.exe" } else { "jar" }
$keytool = if (Test-Path "$jbrBin\keytool.exe") { "$jbrBin\keytool.exe" } else { "keytool" }
$javaHome = if (Test-Path $jbrBin) { Split-Path $jbrBin -Parent } else { $env:JAVA_HOME }
if ($javaHome) { $env:JAVA_HOME = $javaHome }

$aapt2 = "$bt\aapt2.exe"
$d8 = "$bt\d8.bat"
$zipalign = "$bt\zipalign.exe"
$apksigner = "$bt\apksigner.bat"

foreach ($req in @($androidJar, $aapt2, $d8, $zipalign, $apksigner)) {
    if (-not (Test-Path $req)) {
        Write-Error "No encontrado: $req"
        exit 1
    }
}

$buildDir = Join-Path $root 'build'
if (Test-Path $buildDir) { Remove-Item $buildDir -Recurse -Force }
$stubCls = Join-Path $buildDir 'stub_classes'
$genDir = Join-Path $buildDir 'gen'
$appCls = Join-Path $buildDir 'app_classes'
$dexDir = Join-Path $buildDir 'dex'
New-Item -ItemType Directory -Path $stubCls, $genDir, $appCls, $dexDir -Force | Out-Null

Write-Host "[1/5] Compilando xposed-stub (compileOnly)..."
$stubFiles = (Get-ChildItem "$root\xposed-stub" -Filter '*.java' -Recurse).FullName
& $javac --release 11 -cp $androidJar -d $stubCls @stubFiles
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$stubJar = Join-Path $buildDir 'xposed-stub.jar'
& $jarExe cf $stubJar -C $stubCls .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[2/5] Compilando recursos con aapt2..."
$resZip = Join-Path $buildDir 'res.zip'
$baseApk = Join-Path $buildDir 'base.apk'
& $aapt2 compile --dir "$root\app\res" -o $resZip
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $aapt2 link -o $baseApk -I $androidJar --manifest "$root\app\AndroidManifest.xml" --java $genDir -A "$root\app\assets" $resZip
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[3/5] Compilando fuentes Java de ElKing BlurUI..."
$appJava = (Get-ChildItem "$root\app\src" -Filter '*.java' -Recurse).FullName + (Get-ChildItem $genDir -Filter '*.java' -Recurse).FullName
& $javac --release 11 -cp "$androidJar;$stubJar" -d $appCls @appJava
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "[4/5] Generando DEX con d8 (min-api 33)..."
$appJar = Join-Path $buildDir 'app-classes.jar'
& $jarExe cf $appJar -C $appCls .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $d8 --release --min-api 33 --lib $androidJar --output $dexDir $appJar
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$apkZip = [System.IO.Compression.ZipFile]::Open($baseApk, [System.IO.Compression.ZipArchiveMode]::Update)
try {
    foreach ($dexFile in (Get-ChildItem $dexDir -Filter '*.dex')) {
        $existing = $apkZip.GetEntry($dexFile.Name)
        if ($existing) { $existing.Delete() }
        [System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $apkZip, $dexFile.FullName, $dexFile.Name, [System.IO.Compression.CompressionLevel]::Optimal
        ) | Out-Null
    }
} finally {
    $apkZip.Dispose()
}

Write-Host "[5/5] Alineando y firmando ElKingBlurUI_v2.2.0-beta.10.apk..."
$alignedApk = Join-Path $buildDir 'aligned.apk'
& $zipalign -f 4 $baseApk $alignedApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$keystore = Join-Path $env:USERPROFILE '.elkingtech_signing.jks'
if (-not (Test-Path $keystore)) {
    $prevEap = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & $keytool -genkeypair -keystore $keystore -storepass elkingtech123 -keypass elkingtech123 `
        -alias elkingtech -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=ElKing Tech Solutions, OU=Mobile, O=ElKing Tech Solutions, L=Santa Elena, C=EC" 2>&1 | Out-Null
    $ktExit = $LASTEXITCODE
    $ErrorActionPreference = $prevEap
    if ($ktExit -ne 0) { exit $ktExit }
}

$outApk = Join-Path $root 'ElKingBlurUI_v2.2.0-beta.10.apk'
if (Test-Path $outApk) { Remove-Item $outApk -Force }
& $apksigner sign --ks $keystore --ks-pass pass:elkingtech123 --ks-key-alias elkingtech --key-pass pass:elkingtech123 --out $outApk $alignedApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
& $apksigner verify $outApk
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Write-Host "COMPILACIÓN EXITOSA:"
Write-Host "  APK -> $outApk"
