# Script rápido para instalar Docker Compose

$outputPath = "$env:USERPROFILE\.docker\cli-plugins\docker-compose.exe"
$url = "https://github.com/docker/compose/releases/download/v2.28.0/docker-compose-windows-x86_64.exe"

# Crear directorio
New-Item -ItemType Directory -Path "$env:USERPROFILE\.docker\cli-plugins" -Force -ErrorAction SilentlyContinue | Out-Null

# Descargar usando .NET
Write-Host "Descargando Docker Compose v2.28.0..."
[System.Net.ServicePointManager]::SecurityProtocol = [System.Net.SecurityProtocolType]::Tls12
$client = New-Object System.Net.WebClient
$client.DownloadFile($url, $outputPath)

Write-Host "Docker Compose descargado en: $outputPath"
Write-Host "Verificando instalación..."
& $outputPath --version

