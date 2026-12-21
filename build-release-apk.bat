@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "APP_NAME=TK Pro"
set "APP_APK_NAME=TK-Pro-release.apk"
set "APP_ID=com.rzlabs.tkpro"
set "NO_PAUSE=0"
set "RUN_TESTS=0"

for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" set "NO_PAUSE=1"
    if /i "%%~A"=="--test" set "RUN_TESTS=1"
)

echo ==================================================
echo   %APP_NAME% - Release APK Builder ^(Minified^)
echo ==================================================
echo.

if not exist "gradlew.bat" (
    echo [ERROR] gradlew.bat not found in: %CD%
    goto end_fail
)

set "GRADLE_FILE="
if exist "app\build.gradle.kts" set "GRADLE_FILE=app\build.gradle.kts"
if not defined GRADLE_FILE if exist "app\build.gradle" set "GRADLE_FILE=app\build.gradle"

set "CUR_CODE="
set "CUR_NAME="
set "NEXT_CODE="
set "NEXT_NAME="

if not defined GRADLE_FILE goto skip_version
set "TMP_OUT=%TEMP%\apk_ver_%RANDOM%.txt"
powershell -NoProfile -Command "$t=[IO.File]::ReadAllText($env:GRADLE_FILE); $c=[regex]::Match($t,'versionCode\s*=\s*(\d+)').Groups[1].Value; $n=[regex]::Match($t,'versionName\s*=\s*\x22([^\x22]+)\x22').Groups[1].Value; if(-not $c){$c='1'}; if(-not $n){$n='1.0'}; $nc=([int]$c)+1; if($n -match '^(.*?)(\d+)$'){$nn=$matches[1]+(([int]$matches[2])+1)}else{$nn=$n+'.1'}; [IO.File]::WriteAllText($env:TMP_OUT, ($c+'|'+$n+'|'+$nc+'|'+$nn))"
if exist "%TMP_OUT%" (
    for /f "usebackq tokens=1,2,3,4 delims=|" %%a in ("%TMP_OUT%") do (
        set "CUR_CODE=%%a"
        set "CUR_NAME=%%b"
        set "NEXT_CODE=%%c"
        set "NEXT_NAME=%%d"
    )
    del /q "%TMP_OUT%" >nul 2>&1
)

if not defined CUR_NAME goto skip_version
echo Current Version : v%CUR_NAME% ^(code %CUR_CODE%^)
echo Next Auto       : v%NEXT_NAME% ^(code %NEXT_CODE%^)
echo.
set "VER_CHOICE="
set /p "VER_CHOICE=Update version? [Enter=auto v%NEXT_NAME% | N=keep v%CUR_NAME% | custom e.g. 1.2.0]: "
if /i "%VER_CHOICE%"=="n" goto keep_version
if /i "%VER_CHOICE%"=="no" goto keep_version
if not defined VER_CHOICE (
    set "TARGET_NAME=%NEXT_NAME%"
) else (
    set "TARGET_NAME=%VER_CHOICE%"
)
set "TARGET_CODE=%NEXT_CODE%"
powershell -NoProfile -Command "$p=$env:GRADLE_FILE; $t=[IO.File]::ReadAllText($p); $t=[regex]::Replace($t,'(versionCode\s*=\s*)\d+',('${1}'+$env:TARGET_CODE),1); $t=[regex]::Replace($t,'(versionName\s*=\s*\x22)[^\x22]+(\x22)',('${1}'+$env:TARGET_NAME+'${2}'),1); [IO.File]::WriteAllText($p,$t,(New-Object Text.UTF8Encoding($false)))"
if errorlevel 1 (
    echo [ERROR] Failed to update version in %GRADLE_FILE%.
    goto end_fail
)
set "CUR_CODE=%TARGET_CODE%"
set "CUR_NAME=%TARGET_NAME%"
echo [OK] Version updated to v%CUR_NAME% ^(code %CUR_CODE%^)
goto after_version

:keep_version
echo [OK] Keeping version v%CUR_NAME% ^(code %CUR_CODE%^)

:after_version
echo.

:skip_version
if "%RUN_TESTS%"=="1" goto run_tests_now
set "TEST_CHOICE="
set /p "TEST_CHOICE=Run unit tests before building? [y/N]: "
if /i "%TEST_CHOICE%"=="y" set "RUN_TESTS=1"
if /i "%TEST_CHOICE%"=="yes" set "RUN_TESTS=1"

:run_tests_now
if "%RUN_TESTS%"=="1" (
    echo.
    echo [1/3] Running unit tests ^(testDebugUnitTest^)...
    call gradlew.bat testDebugUnitTest
    if errorlevel 1 (
        echo.
        echo [ERROR] Unit tests failed. Aborting APK build.
        goto end_fail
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
    goto end_fail
)

set "SRC_APK=app\build\outputs\apk\release\app-release.apk"
if not exist "%SRC_APK%" (
    echo.
    echo [ERROR] Expected APK not found at: %SRC_APK%
    goto end_fail
)

echo.
echo [3/3] Copying latest APK to Desktop\Project-Builds...
set "DESKTOP_DIR="
set "TMP_DESK=%TEMP%\apk_desk_%RANDOM%.txt"
powershell -NoProfile -Command "[IO.File]::WriteAllText($env:TMP_DESK, [Environment]::GetFolderPath('Desktop'))"
if exist "%TMP_DESK%" (
    for /f "usebackq delims=" %%D in ("%TMP_DESK%") do set "DESKTOP_DIR=%%D"
    del /q "%TMP_DESK%" >nul 2>&1
)
if not defined DESKTOP_DIR set "DESKTOP_DIR=%USERPROFILE%\Desktop"

set "DEST_DIR=%DESKTOP_DIR%\Project-Builds"
if not exist "%DEST_DIR%" mkdir "%DEST_DIR%"
set "DEST_APK=%DEST_DIR%\%APP_APK_NAME%"

copy /Y "%SRC_APK%" "%DEST_APK%" >nul
if errorlevel 1 (
    echo [ERROR] Failed to copy APK to: %DEST_APK%
    goto end_fail
)

echo.
echo ==================================================
echo   BUILD SUCCESSFUL - %APP_NAME%
echo ==================================================
if defined CUR_NAME echo   Version: v%CUR_NAME% ^(code %CUR_CODE%^)
powershell -NoProfile -Command "$f=Get-Item -LiteralPath $env:DEST_APK; $h=(Get-FileHash -LiteralPath $env:DEST_APK -Algorithm SHA256).Hash; $mb=[Math]::Round($f.Length/1MB,2); Write-Host ('  Saved  : '+$f.FullName); Write-Host ('  Size   : '+$mb+' MB ('+$f.Length+' bytes)'); Write-Host ('  SHA256 : '+$h)"
echo.

set "INSTALL_CHOICE="
set /p "INSTALL_CHOICE=Install on Android device now via ADB? [y/N]: "
if /i "%INSTALL_CHOICE%"=="y" goto do_install
if /i "%INSTALL_CHOICE%"=="yes" goto do_install
goto end_ok

:do_install
if exist "%~dp0adb-install.bat" (
    echo.
    call "%~dp0adb-install.bat" --no-pause
) else (
    echo [WARNING] adb-install.bat not found next to this script.
)

:end_ok
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 0

:end_fail
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1