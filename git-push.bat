@echo off
setlocal EnableExtensions
chcp 65001 >nul
cd /d "%~dp0"

echo ==================================================
echo   TK Pro - Git Commit ^& Push Helper
echo ==================================================
echo.

where git >nul 2>&1
if errorlevel 1 (
    echo [ERROR] git is not installed or not in PATH.
    pause
    exit /b 1
)

git rev-parse --is-inside-work-tree >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Current folder is not a Git repository: %CD%
    pause
    exit /b 1
)

set "BRANCH="
for /f "usebackq delims=" %%B in (`git branch --show-current`) do set "BRANCH=%%B"
if not defined BRANCH set "BRANCH=main"

echo Branch : %BRANCH%
echo Remote :
git remote -v
echo.
echo Status :
git status -s
echo.

set "HAS_CHANGES="
for /f "usebackq delims=" %%S in (`git status --porcelain`) do set "HAS_CHANGES=1"

if not defined HAS_CHANGES (
    echo No local uncommitted changes.
    git rev-parse --abbrev-ref --symbolic-full-name @{u} >nul 2>&1
    if not errorlevel 1 (
        for /f "usebackq delims=" %%A in (`git rev-list --count @{u}..HEAD 2^>nul`) do set "AHEAD=%%A"
        if defined AHEAD (
            echo Unpushed commits: %AHEAD%
            if "%AHEAD%"=="0" (
                echo Everything is already up to date!
                pause
                exit /b 0
            )
        )
    )
    set /p "PUSH_ONLY=Push existing commits to origin/%BRANCH%? [Y/n]: "
    if /i "%PUSH_ONLY%"=="n" exit /b 0
    if /i "%PUSH_ONLY%"=="no" exit /b 0
    goto do_push
)

set "COMMIT_MSG="
set /p "COMMIT_MSG=Enter commit message (leave blank for auto timestamp): "
if not defined COMMIT_MSG (
    for /f "usebackq delims=" %%T in (`powershell -NoProfile -Command "Get-Date -Format 'yyyy-MM-dd HH:mm'"`) do set "COMMIT_MSG=chore: update TK Pro %%T"
)

echo.
echo [1/2] Staging and committing: "%COMMIT_MSG%"
git add -A
if errorlevel 1 (
    echo [ERROR] git add failed.
    pause
    exit /b 1
)

git commit -m "%COMMIT_MSG%"
if errorlevel 1 (
    echo [ERROR] git commit failed.
    pause
    exit /b 1
)

:do_push
echo.
echo [2/2] Pushing to origin/%BRANCH%...
git rev-parse --abbrev-ref --symbolic-full-name @{u} >nul 2>&1
if errorlevel 1 (
    git push -u origin "%BRANCH%"
) else (
    git push
)

if errorlevel 1 (
    echo.
    echo [ERROR] git push failed! Check internet connection or GitHub credentials.
    pause
    exit /b 1
)

echo.
echo ==================================================
echo   PUSH SUCCESSFUL (%BRANCH%)
echo ==================================================
pause
exit /b 0
