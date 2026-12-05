@echo off
setlocal DisableDelayedExpansion
if not exist "%~dp0Launch.ps1" (
    echo Error: Launch.ps1 not found in "%~dp0".
    exit /b 1
)
if "%~1"=="" (
    powershell.exe -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File "%~dp0Launch.ps1" --review-launcher
) else (
    powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Launch.ps1" --review-launcher %*
)
exit /b %ERRORLEVEL%
