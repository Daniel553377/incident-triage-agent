#Requires -Version 5.1
# One-click deploy for Windows PowerShell.
#   1. checks Docker,  2. ensures the API key,  3. builds images,
#   4. starts llm-agent and waits until HEALTHY,  5. triages a sample incident.
$ErrorActionPreference = 'Stop'
Set-Location -Path $PSScriptRoot

Write-Host "== Incident Triage - one-click deploy ==" -ForegroundColor Cyan

# 1. Docker must be installed and running.
try { docker info *> $null } catch {
    Write-Error "Docker is not available/running. Install Docker Desktop and start it, then retry."
    exit 1
}

# 2. Ensure an Anthropic API key is available (secret file preferred, .env fallback).
$secretDir  = Join-Path $PSScriptRoot 'secrets'
$secretFile = Join-Path $secretDir 'anthropic_api_key.txt'
if (-not (Test-Path $secretDir)) { New-Item -ItemType Directory -Path $secretDir | Out-Null }

function Test-EnvHasKey {
    $envFile = Join-Path $PSScriptRoot '.env'
    if (Test-Path $envFile) {
        foreach ($line in Get-Content $envFile) {
            if ($line -match '^\s*ANTHROPIC_API_KEY\s*=\s*(\S.*)$') { return $true }
        }
    }
    return $false
}

$secretHasContent = (Test-Path $secretFile) -and ((Get-Content $secretFile -Raw).Trim().Length -gt 0)
if (-not $secretHasContent -and -not (Test-EnvHasKey)) {
    Write-Host "No Anthropic API key found in secrets/anthropic_api_key.txt or .env." -ForegroundColor Yellow
    $secure = Read-Host "Paste your Anthropic API key (input hidden)" -AsSecureString
    $bstr   = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    $plain  = [Runtime.InteropServices.Marshal]::PtrToStringAuto($bstr)
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    if ([string]::IsNullOrWhiteSpace($plain)) { Write-Error "No key entered. Aborting."; exit 1 }
    Set-Content -Path $secretFile -Value $plain.Trim() -NoNewline -Encoding ascii
    Write-Host "Saved key to secrets/anthropic_api_key.txt (git-ignored)." -ForegroundColor Green
} elseif (-not (Test-Path $secretFile)) {
    # Using the .env fallback: create an empty secret file so the compose secret mount resolves.
    New-Item -ItemType File -Path $secretFile | Out-Null
}

# 3. Build both images (first run downloads Maven dependencies).
Write-Host "Building images (first run downloads dependencies, this can take a few minutes)..." -ForegroundColor Cyan
docker compose build
if ($LASTEXITCODE -ne 0) { Write-Error "Image build failed."; exit 1 }

# 4. Start llm-agent and wait until healthy (enforces deploy ordering).
Write-Host "Starting llm-agent and waiting for it to become healthy..." -ForegroundColor Cyan
docker compose up -d --wait llm-agent
if ($LASTEXITCODE -ne 0) {
    Write-Error "llm-agent did not become healthy. Inspect logs with: docker compose logs llm-agent"
    exit 1
}

# 5. Run the orchestrator against a sample incident.
Write-Host "`n== Triaging samples/inc-101.txt ==`n" -ForegroundColor Cyan
docker compose run --rm orchestrator --file /app/samples/inc-101.txt
$code = $LASTEXITCODE
Write-Host "`nDone. Triage another incident, e.g.:" -ForegroundColor Green
Write-Host "  .\run.ps1 --file /app/samples/inc-102.txt"
Write-Host "  .\run.ps1 --text `"auth-service returns 401 invalid token signatures`""
exit $code
