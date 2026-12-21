@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

echo ==================================================
echo   TK Pro - Release APK Builder (Minified)
echo ==================================================
echo.

if not exist "gradlew.bat" (
    echo [ERROR] gradlew.bat not found in: %CD%
    pause
    exit /b 1
)

set "RUN_TESTS=0"
if /i "%~1"=="--test" (
    set "RUN_TESTS=1"
) else (
    set /p "TEST_CHOICE=Run unit tests before building? [y/N]: "
    if /i "%TEST_CHOICE%"=="y" set "RUN_TESTS=1"
    if /i "%TEST_CHOICE%"=="yes" set "RUN_TESTS=1"
)

if "%RUN_TESTS%"=="1" (
    echo.
    echo [1/3] Running unit tests ^(testDebugUnitTest^)...
    call gradlew.bat testDebugUnitTest
    if errorlevel 1 (
        echo.
        echo [ERROR] Unit tests failed. Aborting APK build.
        pause
        exit /b 1
    )
) else (
    echo.
    echo [1/3] Skipping unit tests ^(pass --test to run them^).
)

echo.
echo [2/3] Building minified Release APK ^(assembleRelease^)...
call gradlew.bat assembleRelease
if errorlevel 1 (
    echo.
    echo [ERROR] Release APK build failed!
    pause
    exit /b 1
)

set "SRC_APK=app\build\outputs\apk\release\app-release.apk"
if not exist "%SRC_APK%" (
    echo.
    echo [ERROR] Expected APK not found at: %SRC_APK%
    pause
    exit /b 1
)

echo.
echo [3/3] Copying latest APK to Desktop\Project-Builds...
for /f "usebackq delims=" %%D in (`powershell -NoProfile -Command "[Environment]::GetFolderPath('Desktop')"`) do set "DESKTOP_DIR=%%D"
if not defined DESKTOP_DIR (
    set "DESKTOP_DIR=%USERPROFILE%\Desktop"
)

set "DEST_DIR=%DESKTOP_DIR%\Project-Builds"
if not exist "%DEST_DIR%" mkdir "%DEST_DIR%"
set "DEST_APK=%DEST_DIR%\TK-Pro-release.apk"

copy /Y "%SRC_APK%" "%DEST_APK%" >nul
if errorlevel 1 (
    echo [ERROR] Failed to copy APK to: %DEST_APK%
    pause
    exit /b 1
)

echo.
echo ==================================================
echo   BUILD SUCCESSFUL
echo ==================================================
powershell -NoProfile -Command "$f = Get-Item -LiteralPath '%DEST_APK%'; $h = (Get-FileHash -LiteralPath '%DEST_APK%' -Algorithm SHA256).Hash; $mb = [Math]::Round($f.Length / 1MB, 2); Write-Host ('  Saved  : ' + $f.FullName); Write-Host ('  Size   : ' + $mb + ' MB (' + $f.Length + ' bytes)'); Write-Host ('  SHA256 : ' + $h)"
echo.

set /p "INSTALL_CHOICE=Install on connected Android device via ADB? [y/N]: "
if /i "%INSTALL_CHOICE%"=="y" goto do_install
if /i "%INSTALL_CHOICE%"=="yes" goto do_install
goto done

:do_install
where adb >nul 2>&1
if errorlevel 1 (
    echo [WARNING] adb command not found in PATH. Skipping install.
    goto done
)
echo.
echo Installing %DEST_APK%...
adb install -r "%DEST_APK%"
if errorlevel 1 (
    echo [ERROR] ADB install failed. Make sure device is connected and authorized.
) else (
    echo [OK] App installed successfully!
)

:done
echo.
pause
exit /b 0
