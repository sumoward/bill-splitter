@echo off
setlocal
set "JAVA_HOME=%LOCALAPPDATA%\Programs\jdk-17"
set "ANDROID_HOME=%LOCALAPPDATA%\Android\Sdk"
set "ANDROID_SDK_ROOT=%ANDROID_HOME%"
set "PATH=%JAVA_HOME%\bin;%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\emulator;%PATH%"

if exist "%LOCALAPPDATA%\Programs\IntelliJ IDEA\bin\idea64.exe" (
    echo Starting IntelliJ IDEA with BillSplit...
    start "" "%LOCALAPPDATA%\Programs\IntelliJ IDEA\bin\idea64.exe" "C:\Users\sumow\PycharmProjects\bill-splitter"
) else (
    echo Starting Android Studio with BillSplit...
    start "" "%LOCALAPPDATA%\Programs\Android Studio\bin\studio64.exe" "C:\Users\sumow\PycharmProjects\bill-splitter"
)

echo Starting Samsung Galaxy S24 Ultra (API 35) Emulator...
start "" "%ANDROID_HOME%\emulator\emulator.exe" -avd BillSplit_Galaxy_S24_Ultra -gpu auto

echo Waiting for emulator to finish booting...
adb wait-for-device
:waitloop
for /f "delims=" %%i in ('adb shell getprop sys.boot_completed 2^>nul') do set "BOOTED=%%i"
if not "%BOOTED%"=="1" (
    timeout /t 2 /nobreak >nul
    goto waitloop
)

echo Launching BillSplit on the emulator...
adb shell pm grant com.billsplitter.app android.permission.CAMERA >nul 2>&1
adb shell am start -n com.billsplitter.app/.MainActivity
echo Done! BillSplit is running.
