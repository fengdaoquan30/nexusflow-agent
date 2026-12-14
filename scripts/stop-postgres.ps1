$pgBin = "D:\develop\postgresql\bin"
$pgData = "D:\develop\postgresql\data"

& "$pgBin\pg_ctl.exe" -D $pgData stop -m fast
Write-Host "PostgreSQL 16 stopped." -ForegroundColor Yellow
