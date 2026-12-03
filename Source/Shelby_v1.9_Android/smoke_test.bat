@echo off
rem Usage: smoke_test.bat [path\to\app-debug.apk]
set APK=%~1
if "%APK%"=="" set APK=C:\work\Shelby_v1.9_Android\app\build\outputs\apk\debug\app-debug.apk
node "%~dp0smoke_test.js" "%APK%"
echo.
echo EXITCODE=%ERRORLEVEL%
