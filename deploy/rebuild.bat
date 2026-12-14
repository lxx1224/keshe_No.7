@echo off
rem Rebuild frontend and redeploy into nginx
cd /d %~dp0..\frontend
call npm run build || (echo build failed & pause & exit /b 1)
cd /d %~dp0nginx
rmdir /s /q html\waimai 2>nul
xcopy ..\..\frontend\dist html\waimai /e /i /y >nul
echo redeploy done. Run start.bat if nginx is not running.
pause
