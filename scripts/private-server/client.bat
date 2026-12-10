@echo off
setlocal

set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..\..") do set "ROOT_DIR=%%~fI"
set "ANT_HOME=%ROOT_DIR%\tools\vendor\apache-ant-1.10.5"
set "ANT_BIN=%ANT_HOME%\bin\ant.bat"

set "PRIVATE_PORT="
for /f %%P in ('powershell.exe -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%SCRIPT_DIR%private-server-port.ps1"') do set "PRIVATE_PORT=%%P"
if not defined PRIVATE_PORT (
  pause
  exit /b 1
)

echo Spoiled Milk local client
echo This points the repo client at localhost:%PRIVATE_PORT%.
echo.

call "%SCRIPT_DIR%find-jdk.bat"
if errorlevel 1 (
  pause
  exit /b 1
)

if not exist "%ANT_BIN%" (
  echo Missing bundled Ant launcher:
  echo %ANT_BIN%
  pause
  exit /b 1
)

set "CLIENT_LIB_EXCLUDES=lwjgl/**"
if /i not "%SPOILED_MILK_OPENGL_PRESENTER%"=="false" (
  powershell.exe -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%ROOT_DIR%\scripts\download-lwjgl.ps1" -JavaHome "%JAVA_HOME%"
  if errorlevel 1 (
    echo Could not prepare the OpenGL libraries. Starting with software graphics.
  ) else (
    set "CLIENT_LIB_EXCLUDES="
  )
)

> "%ROOT_DIR%\Client_Base\Cache\ip.txt" echo localhost
> "%ROOT_DIR%\Client_Base\Cache\port.txt" echo %PRIVATE_PORT%

cd /d "%ROOT_DIR%\Client_Base"
call "%ANT_BIN%" compile-and-run "-Dclient.lib.excludes=%CLIENT_LIB_EXCLUDES%" "-Dclient.jvmargs=-Dspoiledmilk.nativeHdInterface=true"
if errorlevel 1 (
  echo.
  echo The client stopped because of an error.
  pause
  exit /b 1
)

echo.
echo The client has closed.
pause
