<#
.SYNOPSIS
    校园外卖订餐系统（乐享外卖）MySQL 逻辑备份与恢复工具（第 7 组）
#>
$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$DbHost = if ($env:DB_HOST) { $env:DB_HOST } else { '127.0.0.1' }
$DbPort = if ($env:DB_PORT) { $env:DB_PORT } else { '3306' }
$DbName = if ($env:DB_NAME) { $env:DB_NAME } else { 'waimai_db' }
$DbUser = if ($env:DB_USER) { $env:DB_USER } else { 'root' }

$ScriptRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$DbRoot = Split-Path -Parent $ScriptRoot
$BackupDir = Join-Path $DbRoot 'backups'
if (-not (Test-Path $BackupDir)) { New-Item -ItemType Directory -Path $BackupDir -Force | Out-Null }

function Get-MySqlCmd($name) {
    $cmd = Get-Command $name -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }
    throw "未找到 $name 命令，请确认已安装 MySQL 客户端并加入系统 PATH。"
}

function Read-DbPassword {
    if ($env:DB_PASSWORD) { return $env:DB_PASSWORD }
    $sec = Read-Host -Prompt "请输入数据库账号 $DbUser 密码" -AsSecureString
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($sec)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

function Invoke-FullBackup {
    $mysqldump = Get-MySqlCmd 'mysqldump'
    $pwd = Read-DbPassword
    $ts = Get-Date -Format 'yyyyMMdd_HHmmss'
    $outFile = Join-Path $BackupDir "${DbName}_full_${ts}.sql"
    $env:MYSQL_PWD = $pwd
    try {
        # --single-transaction 保证 InnoDB 一致性热备，不锁表；包含存储过程/触发器/事件
        & $mysqldump -h $DbHost -P $DbPort -u $DbUser --single-transaction --routines --triggers --events --default-character-set=utf8mb4 --databases $DbName --result-file=$outFile
        if ($LASTEXITCODE -ne 0) { throw "mysqldump 执行失败，退出码 $LASTEXITCODE" }
        $sizeKB = [Math]::Round((Get-Item $outFile).Length / 1KB, 2)
        Write-Host "[成功] 全量逻辑备份已保存: $outFile ($sizeKB KB)" -ForegroundColor Green
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

function Invoke-SchemaBackup {
    $mysqldump = Get-MySqlCmd 'mysqldump'
    $pwd = Read-DbPassword
    $ts = Get-Date -Format 'yyyyMMdd_HHmmss'
    $outFile = Join-Path $BackupDir "${DbName}_schema_${ts}.sql"
    $env:MYSQL_PWD = $pwd
    try {
        & $mysqldump -h $DbHost -P $DbPort -u $DbUser --no-data --routines --triggers --events --default-character-set=utf8mb4 --databases $DbName --result-file=$outFile
        if ($LASTEXITCODE -ne 0) { throw "mysqldump 执行失败，退出码 $LASTEXITCODE" }
        $sizeKB = [Math]::Round((Get-Item $outFile).Length / 1KB, 2)
        Write-Host "[成功] 仅结构与存储程序备份已保存: $outFile ($sizeKB KB)" -ForegroundColor Green
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

function Invoke-Restore {
    $mysql = Get-MySqlCmd 'mysql'
    $files = Get-ChildItem -Path $BackupDir -Filter '*.sql' | Sort-Object LastWriteTime -Descending
    if ($files.Count -eq 0) {
        Write-Host "[提示] 备份目录暂无 .sql 文件: $BackupDir" -ForegroundColor Yellow
        return
    }
    Write-Host "`n可用备份文件:" -ForegroundColor Cyan
    for ($i = 0; $i -lt $files.Count; $i++) {
        $f = $files[$i]
        Write-Host ("  [{0}] {1} ({2:N1} KB, {3})" -f ($i + 1), $f.Name, ($f.Length / 1KB), $f.LastWriteTime)
    }
    $sel = Read-Host -Prompt "请输入要恢复的文件编号（直接回车取消）"
    if ([string]::IsNullOrWhiteSpace($sel)) { return }
    $idx = 0
    if (-not [int]::TryParse($sel, [ref]$idx) -or $idx -lt 1 -or $idx -gt $files.Count) {
        Write-Host "[取消] 编号无效。" -ForegroundColor Yellow
        return
    }
    $target = $files[$idx - 1].FullName
    $confirm = Read-Host -Prompt "警告：恢复将覆盖 ${DbHost}:${DbPort}/${DbName} 当前数据，输入 YES 确认继续"
    if ($confirm -ne 'YES') {
        Write-Host "[已取消] 未执行恢复操作。" -ForegroundColor Yellow
        return
    }
    $pwd = Read-DbPassword
    $env:MYSQL_PWD = $pwd
    try {
        Get-Content -Raw -Encoding UTF8 -Path $target | & $mysql -h $DbHost -P $DbPort -u $DbUser --default-character-set=utf8mb4
        if ($LASTEXITCODE -ne 0) { throw "mysql 恢复失败，退出码 $LASTEXITCODE" }
        Write-Host "[成功] 已从 $target 恢复数据库 $DbName 。" -ForegroundColor Green
    } finally {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

function Show-Backups {
    $files = Get-ChildItem -Path $BackupDir -Filter '*.sql' | Sort-Object LastWriteTime -Descending
    if ($files.Count -eq 0) {
        Write-Host "[提示] 暂无备份文件（目录：$BackupDir）。" -ForegroundColor Yellow
        return
    }
    $files | Select-Object Name, @{N='SizeKB';E={[Math]::Round($_.Length/1KB,2)}}, LastWriteTime | Format-Table -AutoSize
}

while ($true) {
    Write-Host "`n========================================================" -ForegroundColor Cyan
    Write-Host "  校园外卖订餐系统（乐享外卖）数据库备份与恢复工具" -ForegroundColor Cyan
    Write-Host ("  当前目标: {0}@{1}:{2}/{3}" -f $DbUser, $DbHost, $DbPort, $DbName)
    Write-Host "========================================================" -ForegroundColor Cyan
    Write-Host "  [1] 全量一致性热备（表结构 + 数据 + 视图 + 触发器 + 存储过程）"
    Write-Host "  [2] 仅结构与存储程序备份（不含业务数据）"
    Write-Host "  [3] 从历史备份文件恢复数据库"
    Write-Host "  [4] 查看已有备份文件列表"
    Write-Host "  [0] 退出"
    $choice = Read-Host -Prompt "请选择操作编号"
    try {
        switch ($choice) {
            '1' { Invoke-FullBackup }
            '2' { Invoke-SchemaBackup }
            '3' { Invoke-Restore }
            '4' { Show-Backups }
            '0' { exit 0 }
            default { Write-Host "无效选项，请重新输入。" -ForegroundColor Yellow }
        }
    } catch {
        Write-Host "[错误] $($_.Exception.Message)" -ForegroundColor Red
    }
}
