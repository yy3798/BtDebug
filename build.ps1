$ErrorActionPreference = 'Stop'
$root = 'C:\Users\Administrator\Doubao\chats\2026-12-28\new-chat\BluetoothDebugger'
$jdk = 'C:\AndroidToolchain\jdk\jdk-17.0.21.1+2'
$sdk = 'C:\AndroidToolchain\sdk'
$bt = "$sdk\build-tools\34.0.0"
$androidJar = "$sdk\platforms\android-34\android.jar"
$build = "$root\build"

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:Path = "$jdk\bin;$env:Path"

if (Test-Path $build) { Remove-Item -Recurse -Force $build }
New-Item -ItemType Directory -Force -Path "$build\gen", "$build\classes", "$build\dex", "$root\output" | Out-Null

Write-Host '== 1. aapt2 compile =='
& "$bt\aapt2.exe" compile --dir "$root\res" -o "$build\res.zip"
if ($LASTEXITCODE -ne 0) { throw 'aapt2 compile failed' }

Write-Host '== 2. aapt2 link =='
& "$bt\aapt2.exe" link -o "$build\base.apk" -I $androidJar --manifest "$root\AndroidManifest.xml" -R "$build\res.zip" --java "$build\gen" --min-sdk-version 23 --target-sdk-version 34 --version-code 8 --version-name 2.1.2 --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw 'aapt2 link failed' }

Write-Host '== 3. javac =='
$srcs = @()
$srcs += (Get-ChildItem "$root\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
$srcs += (Get-ChildItem "$build\gen" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$jdk\bin\javac.exe" -encoding UTF-8 -nowarn -source 8 -target 8 -bootclasspath $androidJar -d "$build\classes" @srcs
if ($LASTEXITCODE -ne 0) { throw 'javac failed' }
Write-Host ("classes: " + (Get-ChildItem "$build\classes" -Recurse -Filter *.class).Count)

Write-Host '== 4. jar + d8 =='
& "$jdk\bin\jar.exe" cf "$build\classes.jar" -C "$build\classes" .
& "$bt\d8.bat" --release --min-api 23 --lib $androidJar --output "$build\dex" "$build\classes.jar"
if ($LASTEXITCODE -ne 0) { throw 'd8 failed' }
Get-ChildItem "$build\dex" | Select-Object Name, Length | Format-Table

Write-Host '== 5. add classes.dex =='
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$build\base.apk", 'Update')
$old = $zip.GetEntry('classes.dex')
if ($old) { $old.Delete() }
[System.IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip, "$build\dex\classes.dex", 'classes.dex', [System.IO.Compression.CompressionLevel]::Optimal) | Out-Null
$zip.Dispose()

Write-Host '== 6. zipalign =='
& "$bt\zipalign.exe" -f -p 4 "$build\base.apk" "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'zipalign failed' }

Write-Host '== 7. release keystore =='
$ks = "$root\release.keystore"
$ksAlias = 'btdbg-release'
$ksPass = 'btdbg2026'
if (-not (Test-Path $ks)) {
    & "$jdk\bin\keytool.exe" -genkeypair -keystore $ks -storepass $ksPass -keypass $ksPass -alias $ksAlias -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=y, OU=BTDebug, O=BTDebug, L=Qingyuan, ST=Guangdong, C=CN"
    if ($LASTEXITCODE -ne 0) { throw 'keytool failed' }
}

Write-Host '== 8. apksigner sign =='
$out = "$root\output\btdbg-v2.1.2.apk"
& "$bt\apksigner.bat" sign --ks $ks --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" --ks-key-alias $ksAlias --out $out "$build\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner failed' }

Write-Host '== 9. verify =='
& "$bt\apksigner.bat" verify --verbose $out
if ($LASTEXITCODE -ne 0) { throw 'verify failed' }
& "$bt\aapt2.exe" dump badging $out | Select-Object -First 6
Get-Item $out | Select-Object FullName, Length | Format-List