@echo off
set JDK=C:\tools\jdk17\bin
if exist C:\Users\gopin\Desktop\V1.99\shelby-release.jks del /q C:\Users\gopin\Desktop\V1.99\shelby-release.jks
"%JDK%\keytool.exe" -genkeypair -v -keystore C:\Users\gopin\Desktop\V1.99\shelby-release.jks -alias shelby -keyalg RSA -keysize 2048 -validity 10000 -storepass shelby2026 -keypass shelby2026 -dname "CN=Shelby,OU=Android,O=Shelby,L=Kochi,ST=Kerala,C=IN"
echo EXIT=%ERRORLEVEL%
