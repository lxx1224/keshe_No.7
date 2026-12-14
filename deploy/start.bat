@echo off
rem Start the frontend nginx (port 8081)
cd /d %~dp0nginx
tasklist /FI "IMAGENAME eq nginx.exe" 2>nul | find /I "nginx.exe" >nul
if %errorlevel%==0 (
    echo nginx is already running.
) else (
    start "" nginx.exe
    echo nginx started: http://localhost:8081
)
pause
