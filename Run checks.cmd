@echo off
setlocal
cd /d "%~dp0"
chcp 65001 >nul
set "JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8"
node DemoServer\identity.cjs || exit /b 1
call ScamShield\check-calls.cmd || exit /b 1
node --test --experimental-test-coverage --test-coverage-lines=60 --test-coverage-include="**/DemoServer/server.cjs" DemoServer/server.test.cjs
exit /b %ERRORLEVEL%

