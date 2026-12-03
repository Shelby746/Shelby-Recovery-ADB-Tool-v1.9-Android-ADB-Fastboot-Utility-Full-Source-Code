@echo off
rem Mirror this source tree into C:\work (a plain local path), then build there.
rem Gradle misbehaves on OneDrive-synced folders, hence the mirror.
setlocal
set JAVA_HOME=C:\tools\jdk17
set ANDROID_HOME=C:\tools\android-sdk
set ANDROID_SDK_ROOT=C:\tools\android-sdk
set PATH=%JAVA_HOME%\bin;%PATH%

set SRC=%~dp0
if "%SRC:~-1%"=="\" set SRC=%SRC:~0,-1%
if "%WORK%"=="" set WORK=C:\work\Shelby_v1.9_Android

robocopy "%SRC%" "%WORK%" /MIR /XD build .gradle /NFL /NDL /NJH /NJS /NP > nul

cd /d "%WORK%"
call C:\tools\gradle\gradle-8.14.6\bin\gradle.bat %* --console=plain --no-watch-fs
echo EXIT=%ERRORLEVEL%
endlocal
