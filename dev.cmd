@echo off
setlocal
cd /d "%~dp0"
set "J17=%USERPROFILE%\.gradle\jdks\eclipse_adoptium-17-amd64-windows\jdk-17.0.18+8"
if exist "%J17%\bin\javac.exe" set "JAVA_HOME=%J17%"
if not exist "%JAVA_HOME%\bin\javac.exe" goto missing
findstr /B /C:"JAVA_VERSION=" "%JAVA_HOME%\release" | findstr /C:"17." >nul || goto missing
call gradlew.bat %*
exit /b %errorlevel%
:missing
echo Set JAVA_HOME to a JDK 17 installation.
exit /b 1
