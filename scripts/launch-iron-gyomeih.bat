@echo off
title Mootrius Ironman Helper - RuneLite Dev Launcher (Iron GyomeiH)
cd /d "%~dp0\.."
echo ===================================================================
echo  Mootrius Ironman Helper - Official RuneLite Developer Launcher
echo  Target Account: Iron GyomeiH
echo  Authenticate manually via RuneLite's official Jagex Auth panel.
echo ===================================================================
call gradlew.bat runIronGyomeiH
pause
