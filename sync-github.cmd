@echo off
REM ---------------------------------------------------------------------------
REM One-step "push my latest changes to GitHub".
REM
REM Double-click this file after you have copied an updated project in (for
REM example a fresh export from AI Studio). It stages everything, commits with
REM the message you give it, and pushes to BrT314/Fragment.
REM
REM   sync-github.cmd                       use an automatic timestamped message
REM   sync-github.cmd "fix reminder times"  use your own message
REM
REM Pushing is what triggers the GitHub build, so a few minutes after this
REM finishes the new APK is waiting at:
REM   https://github.com/BrT314/Fragment/releases/latest
REM
REM A wrapper script is used for the same reason as build-apk.cmd: this folder
REM carries a "Low" integrity label, so PowerShell refuses to run unsigned .ps1
REM files here under the RemoteSigned policy.
REM ---------------------------------------------------------------------------
setlocal
cd /d "%~dp0"

set "GIT=D:\AndroidToolchain\git\cmd\git.exe"
if not exist "%GIT%" (
  echo ERROR: git not found at %GIT%
  echo Edit this file and point GIT at your git.exe, or reinstall the toolchain.
  pause
  exit /b 1
)

set "MSG=%~1"
if "%MSG%"=="" set "MSG=Update from local machine"

echo === staging ===
"%GIT%" add -A
REM This file contains "*", which makes git ignore the .gitignore itself, so it
REM has to be added explicitly or every sync would look like it deleted it.
"%GIT%" add -f public/assets/aistudio/.gitignore

echo === changes to commit ===
"%GIT%" status --short

echo === committing ===
"%GIT%" commit -m "%MSG%"
if errorlevel 1 (
  echo.
  echo Nothing to commit, or the commit failed. Continuing to push anyway.
)

echo === pushing to GitHub ===
"%GIT%" push
if errorlevel 1 (
  echo.
  echo PUSH FAILED. If this is the first run, the SSH key may not be trusted yet.
  pause
  exit /b 1
)

echo.
echo Done. The new APK will appear in a few minutes at:
echo   https://github.com/BrT314/Fragment/releases/latest
pause
