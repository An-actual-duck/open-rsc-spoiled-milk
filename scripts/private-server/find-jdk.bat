@echo off
setlocal EnableExtensions DisableDelayedExpansion
set "JDK_HOME="

call :check_jdk "%JAVA_HOME%"
if defined JDK_HOME goto found

for /d %%D in ("%ProgramFiles%\Java\jdk-17*" "%ProgramFiles%\Eclipse Adoptium\jdk-17*" "%ProgramFiles%\Java\jdk-*" "%ProgramFiles%\Eclipse Adoptium\jdk-*") do (
  call :check_jdk "%%~fD"
  if defined JDK_HOME goto found
)

for /f "delims=" %%J in ('where javac.exe 2^>nul') do (
  for %%D in ("%%~dpJ..") do call :check_jdk "%%~fD"
  if defined JDK_HOME goto found
)

echo A Java Development Kit ^(JDK^) 17 or newer is required to build Spoiled Milk.
echo Install JDK 17 or set JAVA_HOME to your JDK folder, then run this file again.
exit /b 1

:found
echo Using JDK at "%JDK_HOME%".
endlocal & set "JAVA_HOME=%JDK_HOME%" & set "JAVACMD=%JDK_HOME%\bin\java.exe"
exit /b 0

:check_jdk
if "%~1"=="" exit /b 0
if not exist "%~1\bin\java.exe" exit /b 0
if not exist "%~1\bin\javac.exe" exit /b 0
if not exist "%~1\release" exit /b 0
for /f "tokens=1,* delims==" %%K in ('findstr /b /c:"JAVA_VERSION=" "%~1\release"') do (
  for /f "tokens=1 delims=.-+" %%V in ("%%~L") do if %%V GEQ 17 set "JDK_HOME=%~f1"
)
exit /b 0
