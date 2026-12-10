@echo off
setlocal EnableExtensions DisableDelayedExpansion
pushd "%~dp0."
if errorlevel 1 (
  echo Could not open the server folder. Extract the ZIP to a local folder and try again.
  pause
  exit /b 1
)
if not exist "runtime\bin\java.exe" (
  popd
  echo Extract the entire private server ZIP before starting the server.
  pause
  exit /b 1
)
if exist "inc\sqlite\private_world.db" goto start
set "scratch=inc\sqlite\new-world-%RANDOM%-%RANDOM%.tmp"
copy /b "inc\sqlite\myworld_seed.db" "%scratch%" >nul
if errorlevel 1 goto seedFailed
ren "%scratch%" "private_world.db"
if exist "%scratch%" del "%scratch%"
if not exist "inc\sqlite\private_world.db" goto seedFailed

:start
"runtime\bin\java.exe" @server.args -cp "lib/*;core-gameplay-overlay.jar;core.jar" com.openrsc.server.Server myworld.conf
set "result=%errorlevel%"
popd
if not "%result%"=="0" (
  pause
  exit /b 1
)
exit /b 0

:seedFailed
if exist "%scratch%" del "%scratch%"
echo Could not create the world save. Extract the entire ZIP to a writable folder.
popd
pause
exit /b 1
