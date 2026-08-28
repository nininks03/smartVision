@echo off
REM ─────────────────────────────────────────────────────────────────────────
REM Real-Time Face Recognition Script (Windows Batch)
REM Usage:  realtime_face_recognition.bat
REM ─────────────────────────────────────────────────────────────────────────

setlocal enabledelayedexpansion

REM Script directory
for %%I in (%~dp0.) do set SCRIPT_DIR=%%~fI
set VENV_DIR=%SCRIPT_DIR%\.venv

REM Activate virtual environment
call "%VENV_DIR%\Scripts\activate.bat"

REM Run the real-time face recognition script
python "%SCRIPT_DIR%\realtime_face_recognition.py"