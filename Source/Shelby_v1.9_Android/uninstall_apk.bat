@echo off
setlocal
set ADB=C:\tools\platform-tools\adb.exe
for /L %%i in (1,1,20) do (
  "%ADB%" uninstall com.shelby.adb.tool > "%TEMP%\adb_un.txt" 2>&1
  findstr /C:"Success" "%TEMP%\adb_un.txt" > nul && goto :done
  timeout /t 2 > nul
)
:done
type "%TEMP%\adb_un.txt"
endlocal
