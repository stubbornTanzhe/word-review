@echo off
setlocal
set "ROOT=%~dp0"
set "APP=%ROOT%review_system\app.py"
set "PY=%USERPROFILE%\.cache\codex-runtimes\codex-primary-runtime\dependencies\python\python.exe"

if not exist "%APP%" (
  echo Cannot find app.py:
  echo %APP%
  echo.
  pause
  exit /b 1
)

if not exist "%PY%" (
  set "PY=python"
)

"%PY%" --version >nul 2>nul
if errorlevel 1 (
  set "PY=py"
  "%PY%" --version >nul 2>nul
  if errorlevel 1 (
    echo Cannot find Python.
    echo Tried bundled Python, python, and py.
    echo.
    pause
    exit /b 1
  )
)

"%PY%" -c "import fitz,pdfplumber,pypdf" >nul 2>nul
if errorlevel 1 (
  echo First-time setup: installing required components...
  echo.
  "%PY%" -m pip --version >nul 2>nul
  if errorlevel 1 (
    echo Python is installed, but pip is unavailable.
    echo Please reinstall Python from https://www.python.org/downloads/
    echo and select "Add python.exe to PATH" during installation.
    echo.
    pause
    exit /b 1
  )
  "%PY%" -m pip install --user --disable-pip-version-check -r "%ROOT%requirements.txt"
  if errorlevel 1 (
    echo.
    echo Installation failed. Check the internet connection, then run this file again.
    echo.
    pause
    exit /b 1
  )
  echo.
  echo Setup complete.
  echo.
)

echo Starting Story Vocabulary Review...
echo The browser should open automatically.
echo If it does not, open http://127.0.0.1:8765
echo Keep this window open while using the system.
echo.

"%PY%" -c "import urllib.request,sys; sys.exit(0 if urllib.request.urlopen('http://127.0.0.1:8765/api/state', timeout=1).status == 200 else 1)" >nul 2>nul
if not errorlevel 1 (
  echo The review system is already running.
  echo Opening http://127.0.0.1:8765
  start "" "http://127.0.0.1:8765"
  echo.
  pause
  exit /b 0
)

"%PY%" -u "%APP%" --host 127.0.0.1 --port 8765 --open

echo.
echo The review system stopped.
echo If there is an error above, send me a screenshot or the text.
echo.
pause
