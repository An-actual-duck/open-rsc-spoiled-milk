$ErrorActionPreference = 'Stop'
$configuration = Join-Path $PSScriptRoot '../../server/myworld.conf'
$ports = @(Get-Content -LiteralPath $configuration | Where-Object { $_ -match '^\s*server_port\s*:' })
$port = 0
if ($ports.Count -ne 1 -or $ports[0] -notmatch '^\s*server_port\s*:\s*([0-9]+)\s*(?:#.*)?$' -or
    -not [int]::TryParse($Matches[1], [ref]$port) -or $port -lt 1 -or $port -gt 65535) {
    throw "Set server_port to a TCP port between 1 and 65535 in $configuration."
}
if ($port -eq 43605) {
    throw 'Refusing to launch a private server/client pair on public port 43605.'
}
$port
