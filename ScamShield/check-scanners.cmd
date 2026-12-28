@echo off
setlocal
cd /d "%~dp0"
set "SRC=app\src\main\java\com\theunstoppables\scamshield"
set "KOTLIN=%ProgramFiles%\Android\Android Studio\plugins\Kotlin\kotlinc\bin\kotlinc.bat"
if not exist "%KOTLIN%" set "KOTLIN=kotlinc.bat"
if not exist build mkdir build
call "%KOTLIN%" "%SRC%\detection\UrlAnalyzer.kt" "%SRC%\sms\SmsAnalyzer.kt" checks\ScannerExamples.kt -include-runtime -d build\scanners.jar || exit /b 1
java -Dfile.encoding=UTF-8 -cp build\scanners.jar ScannerExamplesKt
