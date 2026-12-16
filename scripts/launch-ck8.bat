@echo off
title Mootrius Ironman Helper - RuneLite Dev Launcher (CK8)
cd /d "%~dp0\.."
echo ===================================================================
echo  Mootrius Ironman Helper - Official RuneLite Developer Launcher
echo  Target Account: CK8
echo  Authenticate manually via RuneLite's official Jagex Auth panel.
echo ===================================================================
call gradlew.bat runCk8
pause
