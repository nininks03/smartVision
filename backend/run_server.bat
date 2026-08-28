@echo off
REM ─────────────────────────────────────────────────────────────────────────
REM EchoVision AI Backend – one-shot setup & run script (Windows Batch)
REM Usage:  run_server.bat [port]   (default port: 8000)
REM ─────────────────────────────────────────────────────────────────────────

setlocal enabledelayedexpansion

REM Default port
set PORT=8000
if not "%1"=="" set PORT=%1

REM Script directory
for %%I in (%~dp0.) do set SCRIPT_DIR=%%~fI
set VENV_DIR=%SCRIPT_DIR%\.venv

REM Check for Python
where python >nul 2>nul
if errorlevel 1 (
    echo [ERROR] Python is not installed or not in PATH.
    exit /b 1
)

REM Display info
echo ==^> EchoVision AI Backend
echo     Directory : %SCRIPT_DIR%
echo     Port      : %PORT%
python --version
echo.

REM 1. Create virtual environment if it doesn't exist
if not exist "%VENV_DIR%" (
    echo ==^> Creating Python virtual environment ...
    python -m venv "%VENV_DIR%"
    if errorlevel 1 (
        echo [ERROR] Failed to create virtual environment.
        exit /b 1
    )
)

REM 2. Activate virtual environment
call "%VENV_DIR%\Scripts\activate.bat"
if errorlevel 1 (
    echo [ERROR] Failed to activate virtual environment.
    exit /b 1
)

echo ==^> Virtual environment activated.

REM Ensure pip exists
python -m ensurepip --upgrade >nul 2>nul

REM 3. Upgrade pip safely
echo ==^> Upgrading pip ...
python -m pip install --upgrade pip
if errorlevel 1 (
    echo [WARNING] pip upgrade failed, continuing anyway...
)

REM 4. Install requirements
echo ==^> Installing requirements ...
if exist "%SCRIPT_DIR%\requirements.txt" (
    python -m pip install -r "%SCRIPT_DIR%\requirements.txt"
    if errorlevel 1 (
        echo [ERROR] Failed to install requirements.
        exit /b 1
    )
) else (
    echo [WARNING] requirements.txt not found. Skipping dependency installation.
)

echo.
echo ==^> Starting Django development server on port %PORT% ...
echo.
echo     Endpoints:
echo       GET  http://127.0.0.1:%PORT%/api/health/
echo       POST http://127.0.0.1:%PORT%/api/face/recognize/
echo       POST http://127.0.0.1:%PORT%/api/detect/objects/
echo.

cd /d "%SCRIPT_DIR%"
python manage.py runserver 0.0.0.0:%PORT%

endlocal