#Requires -Version 5.1
# Triage a custom incident once the stack has been deployed.
#   .\run.ps1 --text "<incident text>"
#   .\run.ps1 --file /app/samples/inc-102.txt   (files live under /app/samples in the container)
$ErrorActionPreference = 'Stop'
Set-Location -Path $PSScriptRoot

if ($args.Count -eq 0) {
    Write-Host 'Usage:'
    Write-Host '  .\run.ps1 --text "<incident text>"'
    Write-Host '  .\run.ps1 --file /app/samples/inc-102.txt'
    exit 2
}

docker compose up -d --wait llm-agent | Out-Null
docker compose run --rm orchestrator @args
exit $LASTEXITCODE
