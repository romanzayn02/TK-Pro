@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

set "APP_NAME=TK Pro"
set "APP_APK_PREFIX=TK-Pro"
set "APP_APK_NAME=TK-Pro-release.apk"
set "NO_PAUSE=0"

for %%A in (%*) do (
    if /i "%%~A"=="--no-pause" set "NO_PAUSE=1"
)

echo ==================================================
echo   %APP_NAME% - Git Push ^& GitHub Release APK
echo ==================================================
echo.

where git >nul 2>&1
if errorlevel 1 (
    echo [ERROR] git is not installed or not in PATH.
    goto end_fail
)

set "GRADLE_FILE="
if exist "app\build.gradle.kts" set "GRADLE_FILE=app\build.gradle.kts"
if not defined GRADLE_FILE if exist "app\build.gradle" set "GRADLE_FILE=app\build.gradle"

set "CUR_CODE=1"
set "CUR_NAME=1.0"
if not defined GRADLE_FILE goto after_git_ver
set "TMP_OUT=%TEMP%\git_ver_%RANDOM%.txt"
powershell -NoProfile -Command "$t=[IO.File]::ReadAllText($env:GRADLE_FILE); $c=[regex]::Match($t,'versionCode\s*=\s*(\d+)').Groups[1].Value; $n=[regex]::Match($t,'versionName\s*=\s*\x22([^\x22]+)\x22').Groups[1].Value; if(-not $c){$c='1'}; if(-not $n){$n='1.0'}; [IO.File]::WriteAllText($env:TMP_OUT, ($c+'|'+$n))"
if exist "%TMP_OUT%" (
    for /f "usebackq tokens=1,2 delims=|" %%a in ("%TMP_OUT%") do (
        set "CUR_CODE=%%a"
        set "CUR_NAME=%%b"
    )
    del /q "%TMP_OUT%" >nul 2>&1
)

:after_git_ver
set "APP_TAG=v%CUR_NAME%"

git rev-parse --is-inside-work-tree >nul 2>&1
if errorlevel 1 goto offer_git_init
goto repo_ready

:offer_git_init
echo [INFO] This folder is not a Git repository yet: %CD%
echo.
set "INIT_CHOICE="
set /p "INIT_CHOICE=Initialize Git ^& create a GitHub repo now using gh CLI? [y/N]: "
if /i "%INIT_CHOICE%"=="y" goto do_git_init
if /i "%INIT_CHOICE%"=="yes" goto do_git_init
goto end_ok

:do_git_init
where gh >nul 2>&1
if errorlevel 1 (
    echo [ERROR] gh CLI is not installed or not in PATH.
    goto end_fail
)
set "VIS_FLAG=--private"
set "VIS_CHOICE="
set /p "VIS_CHOICE=Repository visibility? [P=Private / U=Public] (Enter=Private): "
if /i "%VIS_CHOICE%"=="u" set "VIS_FLAG=--public"
if /i "%VIS_CHOICE%"=="public" set "VIS_FLAG=--public"

echo.
echo Initializing Git repository on branch main...
git init -b main
if errorlevel 1 goto end_fail
git add -A
if errorlevel 1 goto end_fail
git commit -m "Initial commit: %APP_NAME% %APP_TAG%"
if errorlevel 1 goto end_fail
echo.
echo Creating GitHub repository ^(%VIS_FLAG%^) and pushing...
gh repo create --source=. %VIS_FLAG% --remote=origin --push
if errorlevel 1 (
    echo [ERROR] gh repo create failed. Check gh auth status or folder name conflict.
    goto end_fail
)
echo [OK] GitHub repository created and initial code pushed!
echo.

:repo_ready
set "BRANCH="
for /f "usebackq delims=" %%B in (`git branch --show-current`) do set "BRANCH=%%B"
if not defined BRANCH set "BRANCH=main"

echo App Version : %APP_TAG% ^(code %CUR_CODE%^)
echo Branch      : %BRANCH%
echo Remote      :
git remote -v
echo.
echo Status      :
git status -s
echo.

set "HAS_CHANGES="
for /f "usebackq delims=" %%S in (`git status --porcelain`) do set "HAS_CHANGES=1"

if not defined HAS_CHANGES goto check_ahead

set "COMMIT_MSG="
set /p "COMMIT_MSG=Enter commit message ^(Enter for auto release message^): "
if defined COMMIT_MSG goto got_commit_msg
set "TMP_TS=%TEMP%\git_ts_%RANDOM%.txt"
powershell -NoProfile -Command "[IO.File]::WriteAllText($env:TMP_TS, (Get-Date -Format 'yyyy-MM-dd HH:mm'))"
set "NOW_TS=now"
if exist "%TMP_TS%" (
    for /f "usebackq delims=" %%T in ("%TMP_TS%") do set "NOW_TS=%%T"
    del /q "%TMP_TS%" >nul 2>&1
)
set "COMMIT_MSG=release: %APP_NAME% %APP_TAG% (%NOW_TS%)"

:got_commit_msg

echo.
echo [1/3] Staging and committing code: "%COMMIT_MSG%"
git add -A
if errorlevel 1 (
    echo [ERROR] git add failed.
    goto end_fail
)
git commit -m "%COMMIT_MSG%"
if errorlevel 1 (
    echo [ERROR] git commit failed.
    goto end_fail
)
goto do_code_push

:check_ahead
echo No local uncommitted code changes.
git rev-parse --abbrev-ref --symbolic-full-name @{u} >nul 2>&1
if errorlevel 1 goto do_code_push
set "AHEAD="
for /f "usebackq delims=" %%A in (`git rev-list --count @{u}..HEAD 2^>nul`) do set "AHEAD=%%A"
if "%AHEAD%"=="0" (
    echo Code is already up to date on origin/%BRANCH%.
    goto apk_step
)
echo Unpushed commits: %AHEAD%

:do_code_push
echo.
echo [2/3] Pushing code to origin/%BRANCH%...
git rev-parse --abbrev-ref --symbolic-full-name @{u} >nul 2>&1
if errorlevel 1 (
    git push -u origin "%BRANCH%"
) else (
    git push
)
if errorlevel 1 (
    echo [ERROR] git push failed! Check internet or GitHub login.
    goto end_fail
)
echo [OK] Code pushed successfully!

:apk_step
echo.
set "DESKTOP_DIR="
set "TMP_DESK=%TEMP%\apk_desk_%RANDOM%.txt"
powershell -NoProfile -Command "[IO.File]::WriteAllText($env:TMP_DESK, [Environment]::GetFolderPath('Desktop'))"
if exist "%TMP_DESK%" (
    for /f "usebackq delims=" %%D in ("%TMP_DESK%") do set "DESKTOP_DIR=%%D"
    del /q "%TMP_DESK%" >nul 2>&1
)
if not defined DESKTOP_DIR set "DESKTOP_DIR=%USERPROFILE%\Desktop"

set "APK_PATH="
if exist "%DESKTOP_DIR%\Project-Builds\%APP_APK_NAME%" set "APK_PATH=%DESKTOP_DIR%\Project-Builds\%APP_APK_NAME%"
if not defined APK_PATH if exist "app\build\outputs\apk\release\app-release.apk" set "APK_PATH=app\build\outputs\apk\release\app-release.apk"

if not defined APK_PATH (
    echo [3/3] No release APK found yet. Run build-release-apk.bat first if you want to upload an APK.
    goto end_ok
)

echo [3/3] Found release APK:
powershell -NoProfile -Command "$f=Get-Item -LiteralPath $env:APK_PATH; $mb=[Math]::Round($f.Length/1MB,2); Write-Host ('  Path     : '+$f.FullName); Write-Host ('  Size     : '+$mb+' MB'); Write-Host ('  Modified : '+$f.LastWriteTime.ToString('yyyy-MM-dd HH:mm:ss'))"
echo.
echo Push APK to GitHub?
echo   [1] Upload %APP_APK_PREFIX%-%APP_TAG%.apk to GitHub Releases tag %APP_TAG% ^(Recommended^)
echo   [2] Copy APK into repo releases\%APP_APK_NAME% ^& git push
echo   [3] Skip APK upload
echo.
set "APK_CHOICE="
set /p "APK_CHOICE=Choose [1/2/3] ^(Enter = 1^): "
if not defined APK_CHOICE set "APK_CHOICE=1"
if "%APK_CHOICE%"=="3" (
    echo [OK] Skipped APK upload.
    goto end_ok
)
if "%APK_CHOICE%"=="2" goto apk_into_repo
goto apk_to_release

:apk_to_release
where gh >nul 2>&1
if errorlevel 1 (
    echo [ERROR] gh CLI not found. Cannot upload GitHub Release.
    goto end_fail
)

set "REL_TAG=%APP_TAG%"
echo.
echo Checking GitHub Release %REL_TAG%...
gh release view "%REL_TAG%" >nul 2>&1
if errorlevel 1 goto create_new_release

echo [WARNING] GitHub Release %REL_TAG% ALREADY exists!
echo   [1] Update existing release %REL_TAG% ^(replace APK asset^)
echo   [2] Enter a NEW release tag instead ^(e.g. v1.1.2^)
echo   [3] Cancel APK upload
echo.
set "EXIST_CHOICE="
set /p "EXIST_CHOICE=Choose [1/2/3] ^(Enter = 1^): "
if not defined EXIST_CHOICE set "EXIST_CHOICE=1"
if "%EXIST_CHOICE%"=="3" (
    echo [OK] Cancelled APK upload.
    goto end_ok
)
if "%EXIST_CHOICE%"=="2" goto ask_custom_tag
goto update_existing_release

:ask_custom_tag
set "CUSTOM_TAG="
set /p "CUSTOM_TAG=Enter new tag name ^(e.g. v1.1.2^): "
if not defined CUSTOM_TAG goto end_ok
set "REL_TAG=%CUSTOM_TAG%"
goto create_new_release

:update_existing_release

set "VER_APK=%TEMP%\%APP_APK_PREFIX%-%REL_TAG%.apk"
copy /Y "%APK_PATH%" "%VER_APK%" >nul
echo Uploading %APP_APK_PREFIX%-%REL_TAG%.apk to existing release %REL_TAG%...
gh release upload "%REL_TAG%" "%VER_APK%" --clobber
set "UP_ERR=%ERRORLEVEL%"
if exist "%VER_APK%" del /q "%VER_APK%" >nul 2>&1
if not "%UP_ERR%"=="0" (
    echo [ERROR] GitHub Release upload failed!
    goto end_fail
)
goto release_done

:create_new_release
set "VER_APK=%TEMP%\%APP_APK_PREFIX%-%REL_TAG%.apk"
copy /Y "%APK_PATH%" "%VER_APK%" >nul
set "TMP_NOTES=%TEMP%\gh_notes_%RANDOM%.txt"
powershell -NoProfile -Command "$f=Get-Item -LiteralPath $env:APK_PATH; $h=(Get-FileHash -LiteralPath $env:APK_PATH -Algorithm SHA256).Hash; $mb=[Math]::Round($f.Length/1MB,2); $txt = '### ' + $env:APP_NAME + ' ' + $env:REL_TAG + [Environment]::NewLine + [Environment]::NewLine + '- **Version:** `' + $env:REL_TAG + '` (versionCode `' + $env:CUR_CODE + '`)' + [Environment]::NewLine + '- **APK File:** `' + $env:APP_APK_PREFIX + '-' + $env:REL_TAG + '.apk` (Minified R8 Release)' + [Environment]::NewLine + '- **Size:** `' + $mb + ' MB` (' + $f.Length + ' bytes)' + [Environment]::NewLine + '- **SHA-256:** `' + $h + '`'; [IO.File]::WriteAllText($env:TMP_NOTES, $txt, (New-Object Text.UTF8Encoding($false)))"
echo Creating NEW GitHub Release %REL_TAG% with %APP_APK_PREFIX%-%REL_TAG%.apk...
gh release create "%REL_TAG%" "%VER_APK%" --title "%APP_NAME% %REL_TAG%" --notes-file "%TMP_NOTES%" --latest
set "CR_ERR=%ERRORLEVEL%"
if exist "%VER_APK%" del /q "%VER_APK%" >nul 2>&1
if exist "%TMP_NOTES%" del /q "%TMP_NOTES%" >nul 2>&1
if not "%CR_ERR%"=="0" (
    echo [ERROR] GitHub Release create failed! Make sure gh auth is active and repo has a GitHub remote.
    goto end_fail
)

:release_done
echo.
echo Cleaning up older GitHub Releases ^(keeping only %REL_TAG%^)...
gh release edit "%REL_TAG%" --latest >nul 2>&1
powershell -NoProfile -Command "$raw = gh release list --limit 100 --json tagName 2>$null; if ($LASTEXITCODE -eq 0 -and $raw) { $rels = $raw | ConvertFrom-Json; foreach ($r in $rels) { $t = $r.tagName; if ($t -and $t -ne $env:REL_TAG) { Write-Host ('  Deleting old release: ' + $t); gh release delete $t --yes --cleanup-tag | Out-Null; git tag -d $t 2>$null | Out-Null } } }"
echo.
set "REL_URL="
for /f "usebackq delims=" %%U in (`gh release view "%REL_TAG%" --json url -q .url 2^>nul`) do set "REL_URL=%%U"
echo ==================================================
echo   RELEASE APK UPLOADED SUCCESSFULLY
echo   Tag  : %REL_TAG%
echo   File : %APP_APK_PREFIX%-%REL_TAG%.apk
if defined REL_URL echo   URL  : %REL_URL%
echo ==================================================
goto end_ok

:apk_into_repo
if not exist "releases" mkdir "releases"
copy /Y "%APK_PATH%" "releases\%APP_APK_NAME%" >nul
if errorlevel 1 (
    echo [ERROR] Failed to copy APK into releases\ folder.
    goto end_fail
)
git add -f "releases\%APP_APK_NAME%"
if errorlevel 1 goto end_fail
git diff --cached --quiet
if not errorlevel 1 (
    echo [OK] Repo APK is already identical to latest build.
    goto end_ok
)
git commit -m "release: attach %APP_APK_NAME% %APP_TAG%"
if errorlevel 1 goto end_fail
git push
if errorlevel 1 goto end_fail
echo.
echo ==================================================
echo   CODE ^& REPO APK PUSHED (%BRANCH%)
echo ==================================================
goto end_ok

:end_ok
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 0

:end_fail
echo.
if "%NO_PAUSE%"=="0" pause
exit /b 1