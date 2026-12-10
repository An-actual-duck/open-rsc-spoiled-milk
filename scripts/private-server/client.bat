@echo off
setlocal

set "SCRIPT_DIR=%~dp0"
for %%I in ("%SCRIPT_DIR%..\..") do set "ROOT_DIR=%%~fI"
set "ANT_HOME=%ROOT_DIR%\tools\vendor\apache-ant-1.10.5"
set "ANT_BIN=%ANT_HOME%\bin\ant.bat"

echo Spoiled Milk local client
echo This points the repo client at localhost:43615.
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

if /i not "%SPOILED_MILK_OPENGL_PRESENTER%"=="false" (
  powershell.exe -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "%ROOT_DIR%\scripts\download-lwjgl.ps1" -JavaHome "%JAVA_HOME%"
  if errorlevel 1 echo Could not prepare the OpenGL libraries. The client may use software graphics.
)

> "%ROOT_DIR%\Client_Base\Cache\ip.txt" echo localhost
> "%ROOT_DIR%\Client_Base\Cache\port.txt" echo 43615

cd /d "%ROOT_DIR%\Client_Base"
call "%ANT_BIN%" compile-and-run "-Dclient.jvmargs=-Dspoiledmilk.nativeHdInterface=true"
if errorlevel 1 (
  echo.
  echo The client stopped because of an error.
  pause
  exit /b 1
)

echo.
echo The client has closed.
pause
