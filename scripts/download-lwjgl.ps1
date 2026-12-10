param([string] $JavaHome = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
# Match the LWJGL release used by download-lwjgl.sh and the desktop build.
$version = '3.3.4'
$repository = 'https://repo.maven.apache.org/maven2/org/lwjgl'
$destination = Join-Path $PSScriptRoot '../PC_Client/lib/lwjgl'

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
        $target = Join-Path $destination $file
        if (Test-Path -LiteralPath $target -PathType Leaf) {
            continue
        }

        $url = "$repository/$module/$version/$file"
        $temporary = "$target.$([Guid]::NewGuid().ToString('N')).tmp"
        Write-Host "Downloading $file"
        try {
            $checksum = (Invoke-WebRequest -UseBasicParsing -Uri "$url.sha1" -TimeoutSec 20).Content.Trim()
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $temporary -TimeoutSec 30
            if ((Get-FileHash -LiteralPath $temporary -Algorithm SHA1).Hash -ine $checksum) {
                throw "Checksum mismatch for $file"
            }

            try {
                [IO.File]::Move($temporary, $target)
            } catch [IO.IOException] {
                # Another launcher may have installed the same verified file.
                if (-not (Test-Path -LiteralPath $target -PathType Leaf)) { throw }
            }
        } finally {
            if (Test-Path -LiteralPath $temporary) { Remove-Item -LiteralPath $temporary }
        }
    }
}

Write-Host "OpenGL libraries ready (LWJGL $version, $native)."
