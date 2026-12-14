@echo off
chcp 65001 >nul
title 乐享外卖数据库备份与恢复工具（第7组）
echo 正在启动数据库备份与恢复控制台...
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\backup_restore.ps1"
if errorlevel 1 (
    echo.
    echo [提示] 执行过程中发生错误或异常退出，错误码：%errorlevel%
)
pause
