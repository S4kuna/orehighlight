@echo off
cd /d "%~dp0"
call gradlew.bat build
echo.
echo Wenn oben BUILD SUCCESSFUL steht: die Mod liegt in build\libs
pause
