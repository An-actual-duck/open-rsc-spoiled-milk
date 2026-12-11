param(
    [int] $ConsoleProcessId,
    [long] $ConsoleStarted,
    [string] $RunDirectory
)

$ErrorActionPreference = 'Stop'
$shutdownTimeoutSeconds = 90

function Remove-LauncherFiles($Directory) {
    foreach ($name in 'server.log', 'errors.log', 'shutdown.request') {
        Remove-Item -LiteralPath (Join-Path $Directory $name) -ErrorAction SilentlyContinue
    }
    try { [IO.Directory]::Delete($Directory) } catch [IO.IOException] { }
}

if (-not $ConsoleProcessId) {
    $RunDirectory = Join-Path ([IO.Path]::GetTempPath()) ("spoiled-milk-server-" + [Guid]::NewGuid().ToString('N'))
    [IO.Directory]::CreateDirectory($RunDirectory) | Out-Null
    $stdout = Join-Path $RunDirectory 'server.log'
    $stderr = Join-Path $RunDirectory 'errors.log'
    $console = [Diagnostics.Process]::GetCurrentProcess()
    $arguments = '-NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "{0}" -ConsoleProcessId {1} -ConsoleStarted {2} -RunDirectory "{3}"' -f
        $PSCommandPath, $PID, $console.StartTime.ToFileTimeUtc(), $RunDirectory
    $supervisor = $null
    $readers = @()
    try {
        # The hidden supervisor has its own console and survives closing this one.
        $supervisor = Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -ArgumentList $arguments `
            -WorkingDirectory $env:SystemRoot -WindowStyle Hidden `
            -RedirectStandardOutput $stdout -RedirectStandardError $stderr -PassThru
        $null = $supervisor.Handle
        $share = [IO.FileShare]::ReadWrite -bor [IO.FileShare]::Delete
        foreach ($file in $stdout, $stderr) {
            $readers += [IO.StreamReader]::new([IO.File]::Open($file, 'Open', 'Read', $share))
        }
        do {
            $finished = $supervisor.WaitForExit(150)
            foreach ($reader in $readers) { [Console]::Write($reader.ReadToEnd()) }
        } until ($finished)
        exit $supervisor.ExitCode
    } finally {
        foreach ($reader in $readers) { $reader.Dispose() }
        if (-not $supervisor -or $supervisor.HasExited) { Remove-LauncherFiles $RunDirectory }
    }
}

$console = Get-Process -Id $ConsoleProcessId -ErrorAction SilentlyContinue
if (-not $console -or $console.StartTime.ToFileTimeUtc() -ne $ConsoleStarted) {
    Remove-LauncherFiles $RunDirectory
    exit 0
}
$Port = & (Join-Path $PSScriptRoot 'private-server-port.ps1')
$mutex = [Threading.Mutex]::new($false, "Local\SpoiledMilk.PrivateServer.$Port")
$ownsLock = $false
try {
    try {
        $ownsLock = $mutex.WaitOne(0)
    } catch [Threading.AbandonedMutexException] {
        $ownsLock = $true
    }
    if (-not $ownsLock) {
        Write-Host 'The private server is already starting or running. Check the first server window.'
        exit 1
    }

    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($listeners.Port -contains $Port) {
        Write-Host "Port $Port is already in use. If your private server window is open, use that server."
        exit 1
    }

    Add-Type -TypeDefinition @'
using System;
using System.ComponentModel;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading.Tasks;

public static class PrivateServerJob
{
    private const uint KillOnJobClose = 0x2000;
    private const int ExtendedLimitInformation = 9;

    [StructLayout(LayoutKind.Sequential)]
    private struct BasicLimits
    {
        public long PerProcessUserTimeLimit, PerJobUserTimeLimit;
        public uint LimitFlags;
        public UIntPtr MinimumWorkingSetSize, MaximumWorkingSetSize;
        public uint ActiveProcessLimit;
        public UIntPtr Affinity;
        public uint PriorityClass, SchedulingClass;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct IoCounters
    {
        public ulong ReadOperationCount, WriteOperationCount, OtherOperationCount;
        public ulong ReadTransferCount, WriteTransferCount, OtherTransferCount;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct ExtendedLimits
    {
        public BasicLimits Basic;
        public IoCounters Io;
        public UIntPtr ProcessMemoryLimit, JobMemoryLimit, PeakProcessMemoryUsed, PeakJobMemoryUsed;
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern IntPtr CreateJobObjectW(IntPtr attributes, IntPtr name);

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool SetInformationJobObject(IntPtr job, int infoClass, ref ExtendedLimits limits, uint length);

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool AssignProcessToJobObject(IntPtr job, IntPtr process);

    [DllImport("kernel32.dll")]
    private static extern IntPtr GetCurrentProcess();

    [DllImport("kernel32.dll")]
    private static extern bool CloseHandle(IntPtr handle);

    public static async Task RelayOutput(Stream input, Stream output)
    {
        try
        {
            await input.CopyToAsync(output);
            return;
        }
        catch (IOException)
        {
            // The visible console can close while the server is saving and still writing.
        }
        await input.CopyToAsync(Stream.Null);
    }

    public static void BindToSupervisorLifetime()
    {
        IntPtr job = CreateJobObjectW(IntPtr.Zero, IntPtr.Zero);
        if (job == IntPtr.Zero)
            throw new Win32Exception(Marshal.GetLastWin32Error());

        try
        {
            ExtendedLimits limits = new ExtendedLimits();
            limits.Basic.LimitFlags = KillOnJobClose;
            if (!SetInformationJobObject(job, ExtendedLimitInformation, ref limits, (uint)Marshal.SizeOf(limits)) ||
                !AssignProcessToJobObject(job, GetCurrentProcess()))
                throw new Win32Exception(Marshal.GetLastWin32Error());
        }
        catch
        {
            CloseHandle(job);
            throw;
        }

        // Closing this non-inheritable handle is the supervisor's last-resort cleanup.
    }
}
'@
    [PrivateServerJob]::BindToSupervisorLifetime()

    if ($console.HasExited) { exit 0 }
    $env:SPOILED_MILK_PRIVATE_SHUTDOWN_FILE = Join-Path $RunDirectory 'shutdown.request'
    $startInfo = [Diagnostics.ProcessStartInfo]::new()
    $startInfo.FileName = $env:ComSpec
    $startInfo.Arguments = '/d /s /c ""{0}" --start-locked {1}"' -f (Join-Path $PSScriptRoot 'server.bat'), $Port
    $startInfo.UseShellExecute = $false
    $startInfo.CreateNoWindow = $true
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $server = [Diagnostics.Process]::Start($startInfo)
    # A console-less child does not inherit the supervisor's redirected output.
    # Drain both pipes while watching the launcher window and the server.
    [Threading.Tasks.Task[]] $outputRelays = @(
        [PrivateServerJob]::RelayOutput($server.StandardOutput.BaseStream, [Console]::OpenStandardOutput())
        [PrivateServerJob]::RelayOutput($server.StandardError.BaseStream, [Console]::OpenStandardError())
    )

    while (-not $server.WaitForExit(150)) {
        if (-not $console.HasExited) { continue }

        Write-Host 'The server window closed. Requesting a clean shutdown.'
        [IO.File]::WriteAllText($env:SPOILED_MILK_PRIVATE_SHUTDOWN_FILE, '')
        if (-not $server.WaitForExit($shutdownTimeoutSeconds * 1000)) {
            Write-Warning 'The server did not finish shutting down. Forcing cleanup.'
            exit 1
        }
        break
    }
    # A descendant can keep a pipe open after cmd exits. Allow final output to
    # drain, then let supervisor exit clean up the job and release the port lock.
    if (-not [Threading.Tasks.Task]::WaitAll($outputRelays, 2000)) {
        Write-Warning 'Server exited with an output pipe still open. Finishing launcher cleanup.'
    }
    exit $server.ExitCode
} finally {
    if ($ownsLock) {
        $mutex.ReleaseMutex()
    }
    $mutex.Dispose()
    if ($console.HasExited) { Remove-LauncherFiles $RunDirectory }
}
