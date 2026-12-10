param([switch]$LaunchAfterCheck)

$ErrorActionPreference = "Stop"

$Repo = "An-actual-duck/open-rsc-spoiled-milk"
$CurrentVersion = "@VERSION@"
$PackageKind = "@PACKAGE_KIND@"
$PayloadDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$InstallDir = Split-Path -Parent $PayloadDir
$ApiUrl = "https://api.github.com/repos/$Repo/releases"

function Stop-BeforeInstalling($reason) {
    $hasClient = Test-Path -LiteralPath (Join-Path $PayloadDir "Spoiled_Milk_Client.jar") -PathType Leaf
    $hasRuntime = $PackageKind -ne "windows-x64" -or
        (Test-Path -LiteralPath (Join-Path $PayloadDir "runtime/bin/java.exe") -PathType Leaf)
    if ($LaunchAfterCheck -and $hasClient -and $hasRuntime) {
        Write-Warning "$reason Starting the installed version ($CurrentVersion)."
        exit 0
    }
    throw $reason
}

Write-Host "Checking for Spoiled Milk updates..."
try {
    $releases = Invoke-RestMethod -Uri $ApiUrl -UseBasicParsing -TimeoutSec 12 `
        -Headers @{ "User-Agent" = "Spoiled-Milk-Updater" }
} catch {
    Stop-BeforeInstalling "Could not check GitHub for updates. $($_.Exception.Message)"
}
if (-not $releases -or $releases.Count -lt 1) {
    Stop-BeforeInstalling "Unable to determine the latest version from GitHub."
}

function Get-NumberSortKey($number) {
    $digits = $number.TrimStart('0')
    if ($digits.Length -eq 0) { $digits = "0" }
    return "{0:D6}:{1}" -f $digits.Length, $digits
}

function Get-VersionSortKey($tagName) {
    $match = [regex]::Match($tagName, '^v(\d+)\.(\d+)\.(\d+)(?:-alpha\.(\d+))?$')
    if (-not $match.Success) {
        return $null
    }

    $stableRank = 1
    $alphaRank = "0"
    if ($match.Groups[4].Success) {
        $stableRank = 0
        $alphaRank = $match.Groups[4].Value
    }

    return "{0}.{1}.{2}.{3}.{4}" -f `
        (Get-NumberSortKey $match.Groups[1].Value), `
        (Get-NumberSortKey $match.Groups[2].Value), `
        (Get-NumberSortKey $match.Groups[3].Value), `
        $stableRank, `
        (Get-NumberSortKey $alphaRank)
}

$latest = $releases |
    Where-Object { $_.tag_name -match '^v\d+\.\d+\.\d+(-alpha\.\d+)?$' } |
    Sort-Object { Get-VersionSortKey $_.tag_name } -Descending |
    Select-Object -First 1
if (-not $latest) {
    Stop-BeforeInstalling "Unable to determine the latest version from GitHub."
}
$latestVersion = $latest.tag_name
if ($latestVersion -eq $CurrentVersion) {
    Write-Host "Spoiled Milk is up to date ($CurrentVersion)."
    exit 0
}

$currentKey = Get-VersionSortKey $CurrentVersion
if (-not $currentKey) {
    Stop-BeforeInstalling "The installed version is unreadable."
}
if ([string]::CompareOrdinal((Get-VersionSortKey $latestVersion), $currentKey) -le 0) {
    Write-Host "Installed version $CurrentVersion is newer than $latestVersion; keeping it."
    exit 0
}

$assetName = "spoiled-milk-$latestVersion-$PackageKind.zip"
$asset = $latest.assets | Where-Object { $_.name -eq $assetName } | Select-Object -First 1
if (-not $asset) {
    Stop-BeforeInstalling "Latest version $latestVersion does not include $assetName."
}

$updateDir = Join-Path $PayloadDir "updates"
$archive = Join-Path $updateDir $assetName
$extractDir = Join-Path $updateDir "extracted"
$packageRoot = Join-Path $extractDir "spoiled-milk-$latestVersion-$PackageKind"
try {
    New-Item -ItemType Directory -Force -Path $updateDir | Out-Null
    if (Test-Path $extractDir) {
        Remove-Item -Recurse -Force $extractDir
    }
    Write-Host "Downloading $assetName..."
    & {
        $ProgressPreference = "SilentlyContinue"
        Invoke-WebRequest -Uri $asset.browser_download_url -OutFile $archive -UseBasicParsing -TimeoutSec 300 `
            -Headers @{ "User-Agent" = "Spoiled-Milk-Updater" }
    }
    Write-Host "Extracting $assetName..."
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [System.IO.Compression.ZipFile]::ExtractToDirectory($archive, $extractDir)
} catch {
    Stop-BeforeInstalling "Could not prepare the Spoiled Milk update. $($_.Exception.Message)"
}
if (-not (Test-Path $packageRoot)) {
    Stop-BeforeInstalling "The downloaded update did not contain the expected package folder."
}

Write-Host "Installing $latestVersion..."
Copy-Item -Path (Join-Path $packageRoot "*") -Destination $InstallDir -Recurse -Force
$legacyFiles = @(
    "Spoiled_Milk_Client.jar",
    "update-spoiled-milk.sh",
    "update-spoiled-milk.ps1",
    "Update Spoiled Milk.cmd",
    "ASSET-SOURCES.txt",
    "VERSION.txt",
    "LICENSE"
) | ForEach-Object { Join-Path $InstallDir $_ }
$legacyDirs = @("Cache", "runtime", "updates") | ForEach-Object { Join-Path $InstallDir $_ }
Remove-Item -Force -ErrorAction SilentlyContinue -Path $legacyFiles
Remove-Item -Recurse -Force -ErrorAction SilentlyContinue -Path $legacyDirs
Remove-Item -Recurse -Force $extractDir

Write-Host "Updated Spoiled Milk from $CurrentVersion to $latestVersion."
