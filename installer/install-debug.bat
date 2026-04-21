@echo off
setlocal

set "APK=%~dp0RTSNationalIdNotifier-debug.apk"
set "ADB=D:\Android\Sdk\platform-tools\adb.exe"

if not exist "%APK%" (
    echo APK not found: "%APK%"
    exit /b 1
)

if not exist "%ADB%" (
    echo ADB not found: "%ADB%"
    echo Install manually from: "%APK%"
    exit /b 1
)

echo Installing RTS National ID Notifier...
"%ADB%" install -r "%APK%"
set "RESULT=%ERRORLEVEL%"

if "%RESULT%"=="0" (
    echo.
    echo Install complete.
) else (
    echo.
    echo Install failed. Make sure USB debugging is enabled and the phone is authorized.
)

exit /b %RESULT%
