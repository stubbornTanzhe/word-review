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
  echo Cannot find Python.
  echo Tried bundled Python and system python.
  echo.
  pause
  exit /b 1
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
