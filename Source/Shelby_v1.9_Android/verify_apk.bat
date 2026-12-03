@echo off
set BT=C:\tools\android-sdk\build-tools\35.0.0
set APK=%1
if "%APK%"=="" set APK=C:\work\Shelby_v1.9_Android\app\build\outputs\apk\debug\app-debug.apk
echo === BADGING ===
"%BT%\aapt2.exe" dump badging "%APK%"
echo.
echo === SIGNATURE ===
"%BT%\apksigner.bat" verify --print-certs "%APK%"
echo.
echo === SIZE ===
dir "%APK%"
