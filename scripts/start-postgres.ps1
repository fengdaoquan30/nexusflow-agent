$pgBin = "D:\develop\postgresql\bin"
$pgData = "D:\develop\postgresql\data"
$pgLog = "D:\develop\postgresql\postgres.log"

& "$pgBin\pg_ctl.exe" -D $pgData status | Out-Null
if ($LASTEXITCODE -eq 0) {
    Write-Host "PostgreSQL 16 is already running." -ForegroundColor Green
} else {
    & "$pgBin\pg_ctl.exe" -D $pgData -l $pgLog start
    Write-Host "PostgreSQL 16 (pgvector) started on 127.0.0.1:5432." -ForegroundColor Green
}
