@echo off
setlocal

if "%~1"=="--start-locked" goto startServer

echo Spoiled Milk private server
echo Keep this window open while people are playing.
echo.

set "SPOILED_MILK_PRIVATE_SERVER_LAUNCHER=%~f0"
powershell.exe -NoProfile -NonInteractive -Command ^
  "$ErrorActionPreference = 'Stop'; $mutex = [Threading.Mutex]::new($false, 'Local\SpoiledMilk.PrivateServer.43615'); $ownsLock = $false;" ^
  "try {" ^
    "try { $ownsLock = $mutex.WaitOne(0) } catch [Threading.AbandonedMutexException] { $ownsLock = $true }" ^
    "if (-not $ownsLock) { Write-Host 'The private server is already starting or running. Check the first server window.'; exit 1 }" ^
    "$listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners();" ^
    "if ($listeners.Port -contains 43615) { Write-Host 'Port 43615 is already in use. If your private server window is open, use that server.'; exit 1 }" ^
    "& $env:SPOILED_MILK_PRIVATE_SERVER_LAUNCHER --start-locked; exit $LASTEXITCODE" ^
  "} finally { if ($ownsLock) { $mutex.ReleaseMutex() }; $mutex.Dispose() }"
set "START_RESULT=%ERRORLEVEL%"
pause
exit /b %START_RESULT%

:startServer
set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..\..") do set "ROOT_DIR=%%~fI"
set "ANT_HOME=%ROOT_DIR%\tools\vendor\apache-ant-1.10.5"
set "ANT_BIN=%ANT_HOME%\bin\ant.bat"
set "DB_PATH=%ROOT_DIR%\server\inc\sqlite\myworld_dev.db"
set "SEED_DB_PATH=%ROOT_DIR%\server\inc\sqlite\myworld_seed.db"

call "%SCRIPT_DIR%find-jdk.bat"
if errorlevel 1 exit /b 1

if not exist "%ANT_BIN%" (
  echo Missing bundled Ant launcher:
  echo %ANT_BIN%
  exit /b 1
)

if not exist "%DB_PATH%" (
  if not exist "%SEED_DB_PATH%" (
    echo Missing seed database:
    echo %SEED_DB_PATH%
    exit /b 1
  )
  echo Creating a fresh local save database...
  copy "%SEED_DB_PATH%" "%DB_PATH%" >nul
) else (
  echo Using existing local save database.
)

> "%ROOT_DIR%\Client_Base\Cache\ip.txt" echo localhost
> "%ROOT_DIR%\Client_Base\Cache\port.txt" echo 43615

echo Building and starting the server...
echo.
cd /d "%ROOT_DIR%\server"
call "%ANT_BIN%" compile-and-run -DconfFile=myworld
if errorlevel 1 (
  echo.
  echo The server stopped because of an error.
  exit /b 1
)

echo.
echo The server has stopped.
exit /b 0
