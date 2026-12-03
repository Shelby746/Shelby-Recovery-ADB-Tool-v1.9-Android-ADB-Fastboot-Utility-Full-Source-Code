@echo off
setlocal
set ADB=C:\tools\platform-tools\adb.exe
set APK=%~1
for /L %%i in (1,1,20) do (
  "%ADB%" install -r -g "%APK%" > "%TEMP%\adb_out.txt" 2>&1
  findstr /C:"Success" "%TEMP%\adb_out.txt" > nul && goto :done
  timeout /t 2 > nul
)
:done
type "%TEMP%\adb_out.txt"
endlocal
