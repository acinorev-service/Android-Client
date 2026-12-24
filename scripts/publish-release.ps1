param(
    [Parameter(Mandatory = $true)][string]$VersionName,
    [Parameter(Mandatory = $true)][int]$VersionCode,
    [string]$ReleaseNotes = "",
    [switch]$Force,
    [int]$MinSupportedVersionCode = 0,
    [string]$Platform = "android",
    [string]$CdnBaseUrl = $env:CDN_PUBLIC_BASE,
    [string]$InternalSecret = $env:CDN_INTERNAL_SECRET,
    [string]$ApkPath = "",
    [switch]$SkipBuild,
    [string]$GradleTask = ":app:assembleRelease"
)

$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
if ([string]::IsNullOrWhiteSpace($CdnBaseUrl)) {
    $CdnBaseUrl = "http://localhost:8090"
}
$CdnBaseUrl = $CdnBaseUrl.TrimEnd("/")

if ([string]::IsNullOrWhiteSpace($InternalSecret)) {
    throw "Set -InternalSecret or CDN_INTERNAL_SECRET environment variable"
}

if (-not $SkipBuild) {
    Push-Location $projectRoot
    try {
        $gradlew = if ($env:OS -eq "Windows_NT") { ".\gradlew.bat" } else { "./gradlew" }
        & $gradlew $GradleTask "--console=plain" "-PappVersionCode=$VersionCode" "-PappVersionName=$VersionName"
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed (exit code $LASTEXITCODE)"
        }
    }
    finally {
        Pop-Location
    }
}

if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $releaseDir = Join-Path $projectRoot "app\build\outputs\apk\release"
    $candidates = @()
    if (Test-Path $releaseDir) {
        $candidates = Get-ChildItem -Path $releaseDir -Filter "*.apk" -File
    }
    if ($candidates.Count -eq 0) {
        throw "APK not found in $releaseDir. Build release or pass -ApkPath"
    }
    $signed = $candidates | Where-Object { $_.Name -notmatch "unsigned" } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($null -eq $signed) {
        throw "Only unsigned APK found. Configure signing (keystore.properties) or pass signed file via -ApkPath"
    }
    $ApkPath = $signed.FullName
}

if (-not (Test-Path $ApkPath)) {
    throw "APK not found: $ApkPath"
}
$apk = Get-Item $ApkPath
if ($apk.Extension -ne ".apk") {
    throw "Expected .apk file: $($apk.FullName)"
}

$uploadUrl = "$CdnBaseUrl/api/releases/upload"
$formArgs = @(
    "-sS", "--fail-with-body",
    "-X", "POST", $uploadUrl,
    "-H", "X-Internal-Secret: $InternalSecret",
    "-F", "file=@$($apk.FullName)",
    "-F", "platform=$Platform",
    "-F", "version_code=$VersionCode",
    "-F", "version_name=$VersionName",
    "-F", "release_notes=$ReleaseNotes",
    "-F", "min_supported_version_code=$MinSupportedVersionCode"
)
if ($Force) {
    $formArgs += @("-F", "force=true")
}

$response = & curl.exe @formArgs
if ($LASTEXITCODE -ne 0) {
    throw "CDN release upload failed: $response"
}

$parsed = $response | ConvertFrom-Json
Write-Output "Release published: $($parsed.data.version_name) (version_code=$($parsed.data.version_code))"
Write-Output "Download: $($parsed.data.download_url)"
Write-Output "SHA-256: $($parsed.data.sha256)"
