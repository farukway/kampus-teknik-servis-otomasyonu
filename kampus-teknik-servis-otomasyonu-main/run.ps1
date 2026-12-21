$ErrorActionPreference = "Stop"
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Set-Location $PSScriptRoot

$LibDir = "lib"
New-Item -ItemType Directory -Force -Path $LibDir | Out-Null

$Dependencies = @{
    "sqlite-jdbc-3.45.3.0.jar" = "https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.45.3.0/sqlite-jdbc-3.45.3.0.jar"
    "slf4j-api-2.0.12.jar"     = "https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.12/slf4j-api-2.0.12.jar"
    "slf4j-simple-2.0.12.jar"  = "https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/2.0.12/slf4j-simple-2.0.12.jar"
    "gson-2.10.1.jar"          = "https://repo1.maven.org/maven2/com/google/code/gson/gson/2.10.1/gson-2.10.1.jar"
    "core-3.5.3.jar"           = "https://repo1.maven.org/maven2/com/google/zxing/core/3.5.3/core-3.5.3.jar"
    "javase-3.5.3.jar"         = "https://repo1.maven.org/maven2/com/google/zxing/javase/3.5.3/javase-3.5.3.jar"
}

foreach ($jar in $Dependencies.Keys) {
    $jarPath = Join-Path $LibDir $jar
    if (-not (Test-Path $jarPath)) {
        Write-Host "[0/3] Eksik bagimlilik indiriliyor: $jar..." -ForegroundColor Yellow
        Invoke-WebRequest -Uri $Dependencies[$jar] -OutFile $jarPath
    }
}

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
