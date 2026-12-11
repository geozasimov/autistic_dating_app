@echo off
cd /d "%~dp0"
for /f "delims=" %%P in ('where python.exe ^| findstr /i /v "WindowsApps"') do (
  "%%P" -c "import sys; sys.exit(sys.version_info < (3,10))" 2>nul
  if not errorlevel 1 (
    "%%P" server.py
    goto done
  )
)
py -3 -c "import sys; sys.exit(sys.version_info < (3,10))" 2>nul
if errorlevel 1 (
  echo Install Python 3.10 or newer and add it to PATH.
) else (
  py -3 server.py
)
:done
pause
