@echo off
title Mootrius Ironman Helper - Dual Account Launcher (CK8 + Iron GyomeiH)
cd /d "%~dp0\.."
echo Launching RuneLite Developer Mode for CK8 and Iron GyomeiH in separate windows...
echo Both accounts keep completely isolated local progress profiles.
start "RuneLite Dev - CK8" cmd /c "scripts\launch-ck8.bat"
start "RuneLite Dev - Iron GyomeiH" cmd /c "scripts\launch-iron-gyomeih.bat"
