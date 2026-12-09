$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$mysqlHome = 'C:\Users\lenovo\Documents\Codex\2026-11-12\e-group\work\mysql\mysql-8.4.8-winx64'
if (-not (Test-NetConnection 127.0.0.1 -Port 13318 -InformationLevel Quiet -WarningAction SilentlyContinue)) {
  Start-Process "$mysqlHome\bin\mysqld.exe" -ArgumentList '--no-defaults',"--basedir=$mysqlHome",'--datadir=E:/groupCode/.local/mysql-data','--bind-address=127.0.0.1','--port=13318','--mysqlx=OFF','--console' -WindowStyle Hidden -RedirectStandardOutput "$PSScriptRoot\.local\mysql.log" -RedirectStandardError "$PSScriptRoot\.local\mysql-error.log"
  Start-Sleep 5
}
$env:RESORT_DB_URL = 'jdbc:mysql://127.0.0.1:13318/group8_resort?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:RESORT_DB_USER = 'group8_local'
$env:RESORT_DB_PASSWORD = Read-Host 'Enter local MySQL password'
if (-not (Test-NetConnection 127.0.0.1 -Port 8080 -InformationLevel Quiet -WarningAction SilentlyContinue)) {
  Start-Process 'C:\Program Files\Java\jdk-21.0.11\bin\java.exe' -ArgumentList '-jar',"$PSScriptRoot\target\resort-1.0.0.jar" -WorkingDirectory $PSScriptRoot -WindowStyle Hidden -RedirectStandardOutput "$PSScriptRoot\.local\app.log" -RedirectStandardError "$PSScriptRoot\.local\app-error.log"
}
for ($attempt = 0; $attempt -lt 60; $attempt++) {
  try { $null = Invoke-WebRequest 'http://127.0.0.1:8080/' -UseBasicParsing; Start-Process 'http://127.0.0.1:8080/'; exit 0 } catch { Start-Sleep 1 }
}
throw 'Website startup timed out. Check .local/app.log'
