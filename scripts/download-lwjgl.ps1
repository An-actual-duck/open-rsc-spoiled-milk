param([string] $JavaHome = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
# Match the LWJGL release used by download-lwjgl.sh and the desktop build.
$version = '3.3.4'
$repository = 'https://repo.maven.apache.org/maven2/org/lwjgl'
$destination = Join-Path $PSScriptRoot '../PC_Client/lib/lwjgl'
$checksums = @{}
foreach ($line in Get-Content -LiteralPath (Join-Path $PSScriptRoot 'download-lwjgl.sha256')) {
    $checksum, $jar = $line -split '\s+', 2
    $checksums[$jar] = $checksum
}

function Get-Sha256($Path) {
    $stream = [IO.File]::OpenRead($Path)
    $digest = [Security.Cryptography.SHA256]::Create()
    try {
        [BitConverter]::ToString($digest.ComputeHash($stream)).Replace('-', '')
    } finally {
        $digest.Dispose()
        $stream.Dispose()
    }
}

if (-not $JavaHome) {
    throw 'Set JAVA_HOME to the JDK used by the desktop client.'
}
$release = Get-Content -LiteralPath (Join-Path $JavaHome 'release') -Raw
$architecture = [regex]::Match($release, '(?m)^OS_ARCH="([^"]+)"').Groups[1].Value
$native = switch -Regex ($architecture) {
    '^(amd64|x86_64)$' { 'natives-windows'; break }
    '^(aarch64|arm64)$' { 'natives-windows-arm64'; break }
    '^(x86|i[3-6]86)$' { 'natives-windows-x86'; break }
    default { throw "Unsupported Windows JDK architecture: $architecture" }
}

New-Item -ItemType Directory -Path $destination -Force | Out-Null
foreach ($module in @('lwjgl', 'lwjgl-glfw', 'lwjgl-opengl')) {
    foreach ($file in @("$module-$version.jar", "$module-$version-$native.jar")) {
        $checksum = $checksums[$file]
        if (-not $checksum) { throw "Missing published checksum for $file" }
        $target = Join-Path $destination $file
        if (Test-Path -LiteralPath $target -PathType Leaf) {
            if ((Get-Sha256 $target) -ieq $checksum) {
                continue
            }
            Write-Host "Replacing damaged OpenGL library $file"
        }

        $url = "$repository/$module/$version/$file"
        $temporary = "$target.$([Guid]::NewGuid().ToString('N')).tmp"
        Write-Host "Downloading $file"
        try {
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $temporary -TimeoutSec 30
            if ((Get-Sha256 $temporary) -ine $checksum) {
                throw "Checksum mismatch for $file"
            }

            try {
                if ([IO.File]::Exists($target)) {
                    [IO.File]::Replace($temporary, $target, [NullString]::Value)
                } else {
                    [IO.File]::Move($temporary, $target)
                }
            } catch [IO.IOException] {
                if (-not [IO.File]::Exists($target) -or
                    (Get-Sha256 $target) -ine $checksum) { throw }
            }
        } finally {
            if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary }
        }
    }
}

Write-Host "OpenGL libraries ready (LWJGL $version, $native)."
