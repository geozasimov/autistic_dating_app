@echo off
cd /d "%~dp0"
if not exist tools mkdir tools
if not exist tools\cloudflared.exe (
  echo Downloading cloudflared from official Cloudflare GitHub release...
  curl.exe -L --fail -o tools\cloudflared.exe https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe
  if errorlevel 1 (
    echo Download failed. Install cloudflared manually and retry.
    pause
    exit /b 1
  )
)
tools\cloudflared.exe tunnel --url http://127.0.0.1:8765
pause
