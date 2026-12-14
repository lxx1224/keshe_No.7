@echo off
rem Stop the frontend nginx gracefully
cd /d %~dp0nginx
nginx.exe -s quit 2>nul
echo nginx stopped.
pause
