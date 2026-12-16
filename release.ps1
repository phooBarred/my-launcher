param(
    [Parameter(Mandatory)][int]$Code,
    [Parameter(Mandatory)][string]$Version,
    [string]$Notes = "",
    [string]$ApkUrl = "",
    [string]$UpdateFeed = "https://github.com/phooBarred/my-launcher/releases/latest/download/update.json",
    [Parameter(Mandatory)][string]$KeyDirectory,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [switch]$AlreadyBuilt
)
$ErrorActionPreference = "Stop"
$PSNativeCommandUseErrorActionPreference = $true
if ($Code -lt 1 -or $Version -notmatch '^[0-9]+[.][0-9]+[a-zA-Z0-9.-]*$') { throw "Invalid release version" }
if ($ApkUrl -and ([uri]$ApkUrl).Scheme -ne "https") { throw "An HTTPS APK URL is required" }
$tools = Join-Path $env:ANDROID_HOME "build-tools/36.1.0"
$key = Join-Path $KeyDirectory "release.p12"
$password = Join-Path $KeyDirectory "release.dpapi"
$lastCode = Join-Path $KeyDirectory "last-release-code"
if (!(Test-Path $key) -or !(Test-Path $password)) { throw "Restore the private signing identity first" }
if ((Test-Path $lastCode) -and ([int](Get-Content $lastCode)) -ge $Code) {
    throw "Increase versionCode before signing a new release"
}
$target = Join-Path $OutputDirectory $Version
if (Test-Path $target) { throw "Output directory already exists. Preserve signed artifacts." }

Push-Location $PSScriptRoot
try {
    if (!$AlreadyBuilt) {
        ./gradlew.bat :assembleLawnWithQuickstepGithubRelease "-PreleaseCode=$Code" "-PreleaseVersion=$Version" "-PupdateFeed=$UpdateFeed" --max-workers=7 --no-configuration-cache --console=plain '-Pkotlin.compiler.execution.strategy=in-process' '-Dorg.gradle.jvmargs=-Xmx9g -Dfile.encoding=UTF-8 -XX:+UseParallelGC'
    }
    $source = (Resolve-Path "build/outputs/apk/lawnWithQuickstepGithub/release/My-Launcher.apk").Path
    $badging = & "$tools/aapt2.exe" dump badging $source
    if (!$badging[0].StartsWith("package: name='com.mylauncher' versionCode='$Code' versionName='$Version'") -or
        $badging -contains "application-debuggable" -or $badging -notcontains "application-label:'My Launcher'") {
        throw "Unexpected release identity"
    }
    $minimum = [int]([regex]::Match(($badging -join [Environment]::NewLine),"minSdkVersion:'(\d+)'").Groups[1].Value)
    if ($minimum -lt 26) {throw "Check minimum Android version"}
    New-Item -ItemType Directory -Path $target -Force | Out-Null
    $signed = Join-Path $target "My-Launcher.apk"
    $secret = Get-Content $password | ConvertTo-SecureString
    try {
        $env:ML_KEY_PASS = [Net.NetworkCredential]::new("", $secret).Password
        & "$tools/apksigner.bat" sign --ks $key --ks-key-alias my-launcher --ks-pass env:ML_KEY_PASS --v4-signing-enabled false --out $signed $source
    } finally {
        Remove-Item Env:ML_KEY_PASS -ErrorAction SilentlyContinue
        $secret.Dispose()
    }
    $verification = & "$tools/apksigner.bat" verify --verbose --print-certs $signed
    if (!($verification -match "certificate SHA-256 digest: ea6f05f50f7ecc55fd929313b057bc25b01c75f648daabb58afefbfc08647256$")) {
        throw "Unexpected signing certificate"
    }
    & "$tools/zipalign.exe" -c -P 16 4 $signed
    $verification | Set-Content (Join-Path $target 'signature.txt')
    $hash = (Get-FileHash $signed -Algorithm SHA256).Hash.ToLowerInvariant()
    "$hash  My-Launcher.apk" | Set-Content (Join-Path $target 'sha256.txt') -Encoding ascii
    [ordered]@{
        package = "com.mylauncher"
        versionCode = $Code
        versionName = $Version
        minSdk = $minimum
        notes = $Notes
        url = $ApkUrl
        sha256 = $hash
    } | ConvertTo-Json | Set-Content (Join-Path $target $(if ($ApkUrl) {"update.json"} else {"update.template.json"})) -Encoding utf8
    $Code | Set-Content -LiteralPath $lastCode
    Write-Output $signed
    Write-Output $verification
    Write-Output $hash
} finally {
    Pop-Location
}
