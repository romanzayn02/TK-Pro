@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "APP_NAME=TK Pro"
set "APP_APK_NAME=TK-Pro-release.apk"
set "APP_ID=com.rzlabs.tkpro"
set "NO_PAUSE=0"
set "APK_ARG="

for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" (
        set "NO_PAUSE=1"
    ) else (
        if not defined APK_ARG set "APK_ARG=%%~A"
    )
)

echo ==================================================
echo   %APP_NAME% - ADB Installer
echo ==================================================
echo.

set "ADB_BIN="
where adb >nul 2>&1
if not errorlevel 1 (
    set "ADB_BIN=adb"
) else (
    if exist "I:\AndroidDev\sdk\platform-tools\adb.exe" (
        set "ADB_BIN=I:\AndroidDev\sdk\platform-tools\adb.exe"
    )
)
if not defined ADB_BIN (
    echo [ERROR] adb not found in PATH or I:\AndroidDev\sdk\platform-tools\adb.exe
    goto end_fail
)

set "APK_PATH="
if defined APK_ARG (
    if exist "%APK_ARG%" set "APK_PATH=%APK_ARG%"
)
if defined APK_PATH goto got_apk_path
set "DESKTOP_DIR="
set "TMP_DESK=%TEMP%\adb_desk_%RANDOM%.txt"
powershell -NoProfile -Command "[IO.File]::WriteAllText($env:TMP_DESK, [Environment]::GetFolderPath('Desktop'))"
if exist "%TMP_DESK%" (
    for /f "usebackq delims=" %%D in ("%TMP_DESK%") do set "DESKTOP_DIR=%%D"
    del /q "%TMP_DESK%" >nul 2>&1
)
if not defined DESKTOP_DIR set "DESKTOP_DIR=%USERPROFILE%\Desktop"
if exist "%DESKTOP_DIR%\Project-Builds\%APP_APK_NAME%" set "APK_PATH=%DESKTOP_DIR%\Project-Builds\%APP_APK_NAME%"
if not defined APK_PATH if exist "app\build\outputs\apk\release\app-release.apk" set "APK_PATH=app\build\outputs\apk\release\app-release.apk"

:got_apk_path

if not defined APK_PATH (
    echo [ERROR] No APK found for %APP_NAME%!
    echo Run build-release-apk.bat first, or drag-and-drop an .apk onto this file.
    goto end_fail
)

echo APK to install:
powershell -NoProfile -Command "$f=Get-Item -LiteralPath $env:APK_PATH; $h=(Get-FileHash -LiteralPath $env:APK_PATH -Algorithm SHA256).Hash; $mb=[Math]::Round($f.Length/1MB,2); Write-Host ('  Path     : '+$f.FullName); Write-Host ('  Size     : '+$mb+' MB ('+$f.Length+' bytes)'); Write-Host ('  Modified : '+$f.LastWriteTime.ToString('yyyy-MM-dd HH:mm:ss')); Write-Host ('  SHA256   : '+$h)"
echo.

:check_devices
set "DEV_COUNT=0"
set "FIRST_SERIAL="
set "TMP_ADB=%TEMP%\adb_dev_%RANDOM%.txt"
powershell -NoProfile -Command "$lines=& $env:ADB_BIN devices 2>$null | Where-Object { $_ -match '\tdevice$' }; $ids=@($lines | ForEach-Object { ($_ -split '\t')[0].Trim() }); $first=if($ids.Count -gt 0){$ids[0]}else{''}; [IO.File]::WriteAllText($env:TMP_ADB, ($ids.Count.ToString()+'|'+$first))"
if exist "%TMP_ADB%" (
    for /f "usebackq tokens=1,2 delims=|" %%a in ("%TMP_ADB%") do (
        set "DEV_COUNT=%%a"
        set "FIRST_SERIAL=%%b"
    )
    del /q "%TMP_ADB%" >nul 2>&1
)

if "%DEV_COUNT%"=="0" goto no_device
if "%DEV_COUNT%"=="1" (
    set "TARGET_SERIAL=%FIRST_SERIAL%"
    echo [OK] Device detected: %TARGET_SERIAL%
    goto do_adb_install
)

echo Multiple Android devices detected:
"%ADB_BIN%" devices -l
echo.
set "TARGET_SERIAL="
set /p "TARGET_SERIAL=Enter device serial ^(Enter for %FIRST_SERIAL%^): "
if not defined TARGET_SERIAL set "TARGET_SERIAL=%FIRST_SERIAL%"
goto do_adb_install

:no_device
echo [INFO] No connected Android device found.
set "WIFI_ADDR="
set /p "WIFI_ADDR=Enter Wireless ADB IP:PORT ^(e.g. 192.168.1.6:40307^), or plug USB ^& press Enter: "
if defined WIFI_ADDR (
    echo Connecting to %WIFI_ADDR%...
    "%ADB_BIN%" connect "%WIFI_ADDR%"
    timeout /t 1 /nobreak >nul
    goto check_devices
)
echo Re-checking USB devices...
timeout /t 1 /nobreak >nul
set "DEV_COUNT2=0"
set "TMP_ADB2=%TEMP%\adb_dev2_%RANDOM%.txt"
powershell -NoProfile -Command "$lines=& $env:ADB_BIN devices 2>$null | Where-Object { $_ -match '\tdevice$' }; [IO.File]::WriteAllText($env:TMP_ADB2, (@($lines).Count.ToString()))"
if exist "%TMP_ADB2%" (
    for /f "usebackq delims=" %%a in ("%TMP_ADB2%") do set "DEV_COUNT2=%%a"
    del /q "%TMP_ADB2%" >nul 2>&1
)
if "%DEV_COUNT2%"=="0" (
    echo [ERROR] Still no connected Android device. Enable USB/Wireless Debugging and retry.
    goto end_fail
)
goto check_devices

:do_adb_install
echo.
echo Installing onto %TARGET_SERIAL%...
"%ADB_BIN%" -s "%TARGET_SERIAL%" install -r "%APK_PATH%"
if errorlevel 1 (
    echo.
    echo [ERROR] ADB install failed!
    goto end_fail
)

echo.
echo ==================================================
echo   INSTALL SUCCESSFUL - %APP_NAME%
echo ==================================================
set "LAUNCH_CHOICE="
set /p "LAUNCH_CHOICE=Launch %APP_NAME% on phone? [Y/n]: "
if /i "%LAUNCH_CHOICE%"=="n" goto end_ok
if /i "%LAUNCH_CHOICE%"=="no" goto end_ok
"%ADB_BIN%" -s "%TARGET_SERIAL%" shell monkey -p "%APP_ID%" -c android.intent.category.LAUNCHER 1 >nul 2>&1
echo [OK] Launch command sent.

:end_ok
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 0

:end_fail
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1