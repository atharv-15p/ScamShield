@echo off
setlocal
cd /d "%~dp0"
echo Build from source using JDK 17, Node 24 and Android SDK 35.
if not exist DemoServer\.env (
 echo Preparing a fresh private demo identity. Use the resulting APK with this server.
 node DemoServer\identity.cjs || exit /b 1
)
call "Run checks.cmd" || exit /b 1
pushd ScamShield
call gradlew.bat :app:assembleDebug
if errorlevel 1 (popd & exit /b 1)
popd
copy /Y ScamShield\app\build\outputs\apk\debug\app-debug.apk ScamShield-Studio.apk || exit /b 1
call "DemoServer\Start Demo.cmd"
