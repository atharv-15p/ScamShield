@echo off
setlocal
cd /d "%~dp0"
if not exist build\call-checks mkdir build\call-checks
set "SRC=app\src\main\java\com\theunstoppables\scamshield"
javac -encoding UTF-8 --release 11 -d build\call-checks "%SRC%\CallRisk.java" "%SRC%\CallMetrics.java" "%SRC%\CallHistory.java" "%SRC%\SessionEvidence.java" "%SRC%\FamilyChannel.java" checks\CallChecks.java checks\ReviewChecks.java "%SRC%\SpeechPack.java" checks\PackChecks.java checks\Perf.java checks\Additional.java || exit /b 1
java -cp build\call-checks com.theunstoppables.scamshield.PackChecks || exit /b 1
java -cp build\call-checks com.theunstoppables.scamshield.CallChecks || exit /b 1
java -cp build\call-checks com.theunstoppables.scamshield.ReviewChecks || exit /b 1
java -cp build\call-checks com.theunstoppables.scamshield.Additional || exit /b 1
java -cp build\call-checks com.theunstoppables.scamshield.Perf

