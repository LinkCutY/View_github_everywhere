param(
    [ValidateSet("All","Windows","Android","Test")]
    [string]$Target="All",
    [string]$SdkRoot=$env:ANDROID_HOME,
    [string]$BuildTools="36.0.0"
)
$ErrorActionPreference = "Stop"
Set-Location -LiteralPath $PSScriptRoot
function Invoke-BuildTool {
    param([string]$Exe)
    & $Exe @args
    if ($LASTEXITCODE -ne 0) { throw "$Exe exited with code $LASTEXITCODE" }
}
$gson="lib/gson-2.11.0.jar"
$ort="lib/onnxruntime-win-x64-1.22.0.jar"
$aar="lib/onnxruntime-android-1.22.0.aar"
if ((Get-FileHash $ort).Hash -ne "5057A636F43588498E4DCDBEBB066D2A4703AD7CC186F17BB4D15BB45278078F") { throw "Windows Runtime checksum mismatch" }
if ((Get-FileHash $aar).Hash -ne "04A4617A9C797CF49225595E45B5546081CB34C86AC817581141577D3B7DBFE2") { throw "Android Runtime checksum mismatch" }
if ((Get-FileHash lib/translation/encoder_model_quantized.onnx).Hash -ne "D3B7912BF6A9BD27E4C074C2DF91D4FF3D5B4BC5F7F6C8D7CC9C805C98FBAFEE") { throw "Encoder checksum mismatch" }
if ((Get-FileHash lib/translation/decoder_model_merged_quantized.onnx).Hash -ne "023BE4F841F4C47CD65FFFCBAA81C0D99D7F7E0138F7BA0E03FA220A4E688AFF") { throw "Decoder checksum mismatch" }
if ((Get-FileHash $gson).Hash -ne "57928D6E5A6EDEB2ABD3770A8F95BA44DCE45F3B23B7A9DC2B309C581552A78B") { throw "Gson checksum mismatch" }
$network=(Get-ChildItem lib/net/*.jar).FullName
$netpath=$network -join ";"
$hashes=@(
    "B1050081B14BB7A3A7E55A4D3EF01B5DCFABC453B4573A4FC019767191D5F4E0",
    "67543F0736FC422AE927ED0E504B98BC5E269FDA0D3500579337CB713DA28412",
    "F9CDCDBFF1F5DE85380AE526977E683726C2AA42DB1ED6E6E50AE89E496E95FD",
    "ACE2A10DC8E2D5FD34925ECAC03E4988B2C0F851650C94B8CEF49BA1BD111478"
)
if (Compare-Object $hashes (Get-FileHash -LiteralPath $network).Hash) { throw "Networking libraries checksum mismatch" }
$run="build/run-"+[DateTime]::UtcNow.Ticks
$classes="$run/classes"
$tests="$run/tests"
$inputDir="$run/input"
New-Item -ItemType Directory -Force -Path $classes,$tests,$inputDir,"build/everywhere-res/drawable-nodpi","build/assets","dist" | Out-Null
$shared=(Get-ChildItem core/everywhere/*.java).FullName
$desktop=(Get-ChildItem desktop/everywhere/*.java).FullName
$checks=(Get-ChildItem tests/everywhere/*.java).FullName
Invoke-BuildTool javac -encoding UTF-8 --release 8 "-Xlint:-options" -cp "$gson;$ort;$netpath" -d $classes @shared
Invoke-BuildTool jar --create --file "$run/core.jar" -C $classes .
Invoke-BuildTool javac -encoding UTF-8 -cp "$gson;$ort;$netpath;$classes" -d $classes @desktop
Invoke-BuildTool javac -encoding UTF-8 -cp "$gson;$ort;$netpath;$classes" -d $tests @checks
$cp="$gson;$ort;$netpath;$classes;$tests"
Set-Content -Path build/classpath.txt -Value $cp -Encoding ASCII
Invoke-BuildTool java "-Dstdout.encoding=UTF-8" "-Djava.awt.headless=true" -cp $cp everywhere.Assets
if (Test-Path tests/everywhere/Checks.java) {
    Invoke-BuildTool java "-Dstdout.encoding=UTF-8" "-Djava.awt.headless=true" --enable-native-access=ALL-UNNAMED -cp $cp everywhere.Checks
}

if ($Target -in "All","Android") {
    $bt=Join-Path $SdkRoot "build-tools/$BuildTools"
    $platform=Join-Path $SdkRoot "platforms/android-36/android.jar"
    $mobile=(Get-ChildItem android/everywhere/*.java).FullName
    New-Item -ItemType Directory -Force -Path "$run/mobile","$run/dex" | Out-Null
    Invoke-BuildTool javac -encoding UTF-8 -source 8 -target 8 "-Xlint:-options" -bootclasspath "$platform;$bt/core-lambda-stubs.jar" -cp "$gson;$netpath;$run/core.jar" -d "$run/mobile" @mobile
    Invoke-BuildTool jar --create --file "$run/mobile.jar" -C "$run/mobile" .
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory((Resolve-Path $aar).Path, "$PSScriptRoot/$run/ort")
    Copy-Item -Recurse "$run/ort/jni" -Destination "$run/dex/lib"
    Invoke-BuildTool java -cp "$bt/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib $platform --output "$run/dex" "$run/core.jar" "$run/mobile.jar" $gson @network "$run/ort/classes.jar"
    Copy-Item lib/GSON-LICENSE.txt -Destination build/assets/
    Copy-Item lib/net/*.txt -Destination build/assets/
    Copy-Item -Recurse -Force lib/translation -Destination build/assets/
    Invoke-BuildTool "$bt/aapt2.exe" compile --dir android/res -o "$run/values.zip"
    Invoke-BuildTool "$bt/aapt2.exe" compile --dir build/everywhere-res -o "$run/images.zip"
    Invoke-BuildTool "$bt/aapt2.exe" link -I $platform --manifest android/AndroidManifest.xml -o "$run/base.apk" "$run/values.zip" "$run/images.zip"
    Invoke-BuildTool jar --extract --file lib/net/okhttp-4.12.0.jar --dir "$run/dex" okhttp3/internal/publicsuffix/
    Invoke-BuildTool jar --update --file "$run/base.apk" -C "$run/dex" okhttp3
    Invoke-BuildTool jar --update --file "$run/base.apk" -C "$run/dex" classes.dex -C "$run/dex" lib -C build assets
    $package=[IO.Compression.ZipFile]::OpenRead((Resolve-Path "$run/base.apk"))
    try {
        foreach ($file in "tokenizer.json","encoder_model_quantized.onnx","decoder_model_merged_quantized.onnx") {
            if (!$package.GetEntry("assets/translation/$file")) { throw "Missing translation asset: $file" }
        }
    } finally { $package.Dispose() }
    Invoke-BuildTool "$bt/zipalign.exe" -f -p 4 "$run/base.apk" "$run/aligned.apk"
    $store=".signing/GitHubEverywhere.p12"
    $passFile=".signing/everywhere-password"
    if (!(Test-Path $store)) {
        New-Item -ItemType Directory -Force -Path .signing | Out-Null
        $secret=New-Object byte[] 32
        $rng=[System.Security.Cryptography.RandomNumberGenerator]::Create()
        $rng.GetBytes($secret)
        $rng.Dispose()
        Set-Content $passFile ([Convert]::ToBase64String($secret)) -Encoding ASCII
        Invoke-BuildTool keytool -genkeypair -storetype PKCS12 -keystore $store "-storepass:file" $passFile -alias everywhere -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=GitHubEverywhere Android"
    }
    Invoke-BuildTool java -jar "$bt/lib/apksigner.jar" sign --ks $store --ks-pass "file:$passFile" --ks-key-alias everywhere --out "dist/GitHubEverywhere-Android.apk" "$run/aligned.apk"
    Invoke-BuildTool java -jar "$bt/lib/apksigner.jar" verify --verbose "dist/GitHubEverywhere-Android.apk"
    Copy-Item "dist/GitHubEverywhere-Android.apk" -Destination "dist/GitHubEverywhere-Android-2.0.0.apk" -Force
}

if ($Target -in "All","Windows") {
    Copy-Item $gson,$ort,lib/GSON-LICENSE.txt -Destination $inputDir
    Copy-Item lib/net/* -Destination $inputDir
    Copy-Item -Recurse lib/translation -Destination $inputDir
    Invoke-BuildTool jar --create --file "$inputDir/GitHubEverywhere.jar" --main-class everywhere.GitHubEverywhere -C $classes .
    Invoke-BuildTool jpackage --type app-image --name GitHubEverywhere --app-version 2.0.0 --vendor GitHubEverywhere --dest "$run/windows" --input $inputDir --main-jar GitHubEverywhere.jar --main-class everywhere.GitHubEverywhere --icon build/GitHubEverywhere.ico --java-options "--enable-native-access=ALL-UNNAMED" --add-modules "java.base,java.desktop,java.logging,java.net.http,java.sql,java.naming,java.management,jdk.crypto.ec,jdk.crypto.mscapi,jdk.unsupported"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::CreateFromDirectory((Resolve-Path "$run/windows").Path, "$PSScriptRoot/$run/GitHubEverywhere-Windows-x64.zip")
    Copy-Item "$run/GitHubEverywhere-Windows-x64.zip" -Destination dist -Force
    Copy-Item "dist/GitHubEverywhere-Windows-x64.zip" -Destination "dist/GitHubEverywhere-Windows-x64-2.0.0.zip" -Force
    $destination = "dist/GitHubEverywhere"
    $running = @(Get-Process -Name GitHubEverywhere -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Path)
    if ($running -contains (Join-Path $PSScriptRoot "dist\GitHubEverywhere\GitHubEverywhere.exe")) {
        $destination = "dist/GitHubEverywhere-2.0.0"
        if ($running -contains (Join-Path $PSScriptRoot "dist\GitHubEverywhere-2.0.0\GitHubEverywhere.exe")) {
            $destination = "dist/GitHubEverywhere-2.0.0-" + [DateTime]::UtcNow.Ticks
        }
    }
    New-Item -ItemType Directory -Force -Path $destination | Out-Null
    Copy-Item -Recurse -Force -Path "$run/windows/GitHubEverywhere/*" -Destination $destination
    Write-Host "GitHubEverywhere desktop: $destination/GitHubEverywhere.exe"
}
Write-Host "GitHubEverywhere $Target build OK"
