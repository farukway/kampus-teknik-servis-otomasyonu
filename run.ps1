$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

$OutDir = "target\classes"
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

Write-Host "[1/3] Kaynaklar kopyalaniyor..." -ForegroundColor Cyan
Copy-Item -Path "src\main\resources\*" -Destination $OutDir -Recurse -Force

Write-Host "[2/3] Java siniflari derleniyor (UTF-8)..." -ForegroundColor Cyan
$JavaFiles = Get-ChildItem -Path "src\main\java" -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
& javac -encoding UTF-8 -cp "lib\*" -d $OutDir $JavaFiles
if ($LASTEXITCODE -ne 0) {
    Write-Host "Derleme hatasi!" -ForegroundColor Red
    exit 1
}

Write-Host "[3/3] Sunucu baslatiliyor..." -ForegroundColor Green
& java "-Dfile.encoding=UTF-8" -cp "$OutDir;lib\*" com.campus.service.Main
