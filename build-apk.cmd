@echo off
REM ---------------------------------------------------------------------------
REM Launcher for build-apk.ps1 - double-click this file, or run it from any shell.
REM
REM Why a wrapper is needed: this workspace directory carries a "Low" mandatory
REM integrity label. PowerShell's RemoteSigned policy treats scripts in such a
REM location as untrusted and refuses to run them without a digital signature
REM ("file is not digitally signed"). Bypassing the policy for this one process
REM is the narrow fix; the batch file itself is not subject to that policy.
REM
REM   build-apk.cmd              build a signed release APK
REM   build-apk.cmd -Debug       build a debug APK instead
REM   build-apk.cmd -Install     build, then install onto a USB-connected phone
REM   build-apk.cmd -Clean       wipe previous build output first
REM ---------------------------------------------------------------------------
setlocal
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0build-apk.ps1" %*
exit /b %ERRORLEVEL%
