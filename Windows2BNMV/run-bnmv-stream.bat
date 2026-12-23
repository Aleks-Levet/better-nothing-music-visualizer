@echo off
setlocal EnableDelayedExpansion

rem run-bnmv-stream.bat
rem
rem Streams this Windows PC's playing audio to BNMV (Better Nothing Music
rem Visualizer) on your phone.
rem
rem Usage:
rem   run-bnmv-stream.bat [--device "Name"] [--gain N] [--listen-port N] ...
rem   run-bnmv-stream.bat --list-devices
rem
rem Optional env override:
rem   set BNMV_BANNER=nerd    Force Nerd Font banner
rem   set BNMV_BANNER=ascii   Force fallback banner
rem
rem Just double-click this file, or run it from a command prompt with any
rem extra options. All arguments are passed straight through to
rem bnmv_stream_windows.py.

chcp 65001 >nul 2>&1

set "BANNER_MODE=ascii"
if /i "%BNMV_BANNER%"=="nerd" (
    set "BANNER_MODE=nerd"
) else if /i "%BNMV_BANNER%"=="nerdfont" (
    set "BANNER_MODE=nerd"
) else if /i "%BNMV_BANNER%"=="ascii" (
    set "BANNER_MODE=ascii"
) else if /i "%BNMV_BANNER%"=="fallback" (
    set "BANNER_MODE=ascii"
) else (
    where powershell >nul 2>&1
    if not errorlevel 1 (
        powershell -NoProfile -Command "$found = $false; $paths = @('HKLM:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Fonts','HKCU:\SOFTWARE\Microsoft\Windows NT\CurrentVersion\Fonts'); foreach ($p in $paths) { if (Test-Path $p) { $props = (Get-ItemProperty -Path $p -ErrorAction SilentlyContinue).PSObject.Properties; foreach ($pr in $props) { if ($pr.Name -match 'Nerd Font|\bNF\b|Symbols Nerd Font' -or $pr.Value -match 'NerdFont|Nerd-Font') { $found = $true; break } } } if ($found) { break } }; if (-not $found) { $roots = @((Join-Path $env:WINDIR 'Fonts'), (Join-Path $env:LOCALAPPDATA 'Microsoft\Windows\Fonts')); foreach ($r in $roots) { if (Test-Path $r) { if (Get-ChildItem -Path $r -Recurse -ErrorAction SilentlyContinue | Where-Object { $_.Name -match 'NerdFont|Nerd-Font|NF' } | Select-Object -First 1) { $found = $true; break } } } }; if ($found) { exit 0 } else { exit 1 }" >nul 2>&1
        if not errorlevel 1 set "BANNER_MODE=nerd"
    )
)

if /i "%BANNER_MODE%"=="nerd" (
    echo ╔══════════════════════════════════════════╗
    echo ║                                          ║
    echo ║  ██████╗ ███╗   ██╗███╗   ███╗██╗   ██╗  ║
    echo ║  ██╔══██╗████╗  ██║████╗ ████║██║   ██║  ║
    echo ║  ██████╔╝██╔██╗ ██║██╔████╔██║██║   ██║  ║
    echo ║  ██╔══██╗██║╚██╗██║██║╚██╔╝██║╚██╗ ██╔╝  ║
    echo ║  ██████╔╝██║ ╚████║██║ ╚═╝ ██║ ╚████╔╝   ║
    echo ║  ╚═════╝ ╚═╝  ╚═══╝╚═╝     ╚═╝  ╚═══╝    ║
    echo ║                                          ║
    echo ║       PC ──▶ Phone Audio Streamer        ║
    echo ║           (Windows / WASAPI)             ║
    echo ║                                          ║
    echo ╚══════════════════════════════════════════╝
) else (
    echo ┌──────────────────────────────────────────┐
    echo │  █▀▀▄ █▄  █ █▄ ▄█ █   █   ▁▂▃▅▇▅▃▂▁      │
    echo │  █▀▀▄ █ █ █ █ █ █ █   █   PC -^> Phone    │
    echo │  █▄▄▀ █  ▀█ █   █  ▀▄▀    WASAPI         │
    echo └──────────────────────────────────────────┘
)
echo.

where python >nul 2>&1
if errorlevel 1 (
    echo [ERROR] Python was not found on PATH.
    echo [HELP] Install it from https://www.python.org/downloads/
    echo        Check "Add python.exe to PATH" during setup, then re-run this script.
    pause
    exit /b 1
)

python -c "import numpy" >nul 2>&1
if errorlevel 1 (
    echo [SETUP] Installing required package: numpy...
    python -m pip install --user numpy
    if errorlevel 1 (
        echo [ERROR] Failed to install numpy. Try running as Administrator, or manually:
        echo         python -m pip install numpy
        pause
        exit /b 1
    )
)

python -c "import soundcard" >nul 2>&1
if errorlevel 1 (
    echo [SETUP] Installing required package: soundcard...
    python -m pip install --user soundcard
    if errorlevel 1 (
        echo [ERROR] Failed to install soundcard. Try running as Administrator, or manually:
        echo         python -m pip install soundcard
        pause
        exit /b 1
    )
)

python "%~dp0bnmv_stream_windows.py" %*

pause
