@echo off
setlocal
cd /d "%~dp0"
title ScamShield Final - private demo
echo Starting ScamShield Final...
if not exist .env (
 echo Missing matching server identity. Use the original DemoServer folder.
 pause
 exit /b 1
)
node server.cjs
pause
