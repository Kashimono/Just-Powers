@echo off
setlocal
cd /d "%~dp0"
echo Installing Blockbench from Windows Package Manager...
winget install -e --id JannisX11.Blockbench --source winget --no-upgrade
if errorlevel 1 echo Check Blockbench installation above. Official download at https://www.blockbench.net/downloads
echo Building Just Powers and generating VS Code launch profiles...
call dev.cmd build genVSCodeRuns
if errorlevel 1 goto failed
echo Build successful. Open File - Plugins in Blockbench and install GeckoLib Models ^& Animations.
call code .
pause
exit /b 0
:failed
echo Setup incomplete. Review the Gradle error above.
pause
exit /b 1
