# Script para instalar Docker Compose en Windows

# Variables
$dockerPath = "$env:USERPROFILE\.docker\cli-plugins"
$composeUrl = "https://github.com/docker/compose/releases/download/v2.28.0/docker-compose-windows-x86_64.exe"
$composeExe = "$dockerPath\docker-compose.exe"

# Crear directorio si no existe
if (-not (Test-Path $dockerPath)) {
    New-Item -ItemType Directory -Path $dockerPath -Force | Out-Null
    Write-Host "Directorio creado: $dockerPath"
}

# Descargar Docker Compose
Write-Host "Descargando Docker Compose..."
try {
    [System.Net.ServicePointManager]::SecurityProtocol = [System.Net.ServicePointManager]::SecurityProtocol -bor [System.Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri $composeUrl -OutFile $composeExe -UseBasicParsing
    Write-Host "Docker Compose instalado exitosamente en: $composeExe"
} catch {
    Write-Host "Error al descargar Docker Compose: $_"
    exit 1
}

# Verificar instalación
docker-compose --version



