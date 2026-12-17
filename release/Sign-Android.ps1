param([switch]$Initialize, [string]$BuildTools = '36.0.0')
$ErrorActionPreference = 'Stop'
$signer = Join-Path $env:ANDROID_HOME "build-tools\$BuildTools\apksigner.bat"
$keytool = Join-Path $env:JAVA_HOME 'bin\keytool.exe'
$private = Join-Path $env:LOCALAPPDATA 'ControlElectrico\Signing'
$passwordFile = "$private\production.dpapi"
$store = "$private\production.p12"
$lineage = "$private\github.lineage"
$alias = 'controlelectrico'
$root = Split-Path $PSScriptRoot
$old = Join-Path $env:USERPROFILE '.android\debug.keystore'
function Check([string]$step) {
    if ($LASTEXITCODE -ne 0) { throw "$step failed: $LASTEXITCODE" }
}
if ($Initialize) {
    if (Test-Path -LiteralPath $private) { throw 'Signing folder already exists. Never overwrite the production identity.' }
    $cert = & $keytool -list -v -keystore $old -alias androiddebugkey -storepass android
    Check 'Read old certificate'
    if (($cert -join '').Replace(':','') -notmatch 'b4f231c666a1bf8817ad705a7d514dce12851d520734112d1a8c5e754900f3c0') {
        throw 'Not the signing key for version 1.8.1'
    }
    New-Item -Path $private -ItemType Directory | Out-Null
    $bytes = New-Object byte[] 36
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    $protected = ConvertTo-SecureString ([Convert]::ToBase64String($bytes)) -AsPlainText -Force
    [IO.File]::WriteAllText($passwordFile, (ConvertFrom-SecureString $protected))
}
$secret = ConvertTo-SecureString ([IO.File]::ReadAllText($passwordFile))
try {
    $env:CONTROL_ELECTRICO_SIGN = [Net.NetworkCredential]::new('', $secret).Password
    if ($Initialize) {
        & $keytool -genkeypair -alias $alias -keystore $store -storetype PKCS12 -storepass:env CONTROL_ELECTRICO_SIGN -keyalg RSA -keysize 3072 -validity 15000 -dname 'CN=Control Electrico, O=Gwr4rd, C=PE'
        Check 'Generate production key'
        & $signer rotate --out $lineage --old-signer --ks $old --ks-key-alias androiddebugkey --ks-pass pass:android --set-installed-data true --set-shared-uid false --set-permission false --set-rollback false --set-auth false --new-signer --ks $store --ks-key-alias $alias --ks-pass env:CONTROL_ELECTRICO_SIGN
        Check 'Rotation'
        return
    }
    $outputs = "$root\app\build\outputs"
    $build = Get-Content -Raw "$outputs\apk\release\output-metadata.json" | ConvertFrom-Json
    $version = $build.elements[0].versionName
    $folder = Join-Path (Split-Path $root) "ReleaseArtifacts\v$version"
    New-Item $folder -ItemType Directory -Force | Out-Null
    foreach ($variant in 'release','huawei') {
        $info = Get-Content -Raw "$outputs\apk\$variant\output-metadata.json" | ConvertFrom-Json
        if ($info.elements[0].versionName -ne $version -or $info.elements[0].versionCode -ne $build.elements[0].versionCode -or $info.applicationId -ne 'com.gerar.controlelectrico') { throw 'Unexpected Android package' }
        $source = "$outputs\apk\$variant\$($info.elements[0].outputFile)"
        $channel = if ($variant -eq 'release') { 'Android' } else { 'Huawei' }
        $apk = "$folder\ControlElectrico-$channel-$version.apk"
        $flags = @('--v4-signing-enabled','false')
        if ($variant -eq 'release') {
            # Android 10+ supports v3. Never sign v1/v2 with the retired debug key.
            # API 29 checks the AndroidX receiver permission against the previous signer.
            $transition = "$private\transition-v18.lineage"
            if (-not (Test-Path -LiteralPath $transition)) {
                & $signer lineage --in $lineage --out $transition --signer --ks $old --ks-key-alias androiddebugkey --ks-pass pass:android --set-permission true
                Check 'Enable permission migration'
            }
            $flags += @('--lineage',$transition,'--rotation-min-sdk-version','28','--v1-signing-enabled','false','--v2-signing-enabled','false')
        } else {
            $flags += @('--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','true')
        }
        & $signer sign --ks $store --ks-key-alias $alias --ks-pass env:CONTROL_ELECTRICO_SIGN @flags --out $apk $source
        Check "Sign $channel"
        & $signer verify --verbose --print-certs $apk
        Check "Verify $channel"
    }
    $bundle = "$folder\ControlElectrico-Android-$version.aab"
    & "$env:JAVA_HOME\bin\jarsigner.exe" -keystore $store -storepass:env CONTROL_ELECTRICO_SIGN -signedjar $bundle "$outputs\bundle\release\app-release.aab" $alias
    Check 'Sign AAB'
    & "$env:JAVA_HOME\bin\jarsigner.exe" -verify $bundle
    Check 'Verify AAB'
} finally {
    Remove-Item Env:CONTROL_ELECTRICO_SIGN -ErrorAction SilentlyContinue
    $secret.Dispose()
}
