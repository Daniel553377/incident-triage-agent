#!/usr/bin/env bash
# One-click deploy for Linux/macOS/Git-Bash.
#   1. checks Docker,  2. ensures the API key,  3. builds images,
#   4. starts llm-agent and waits until HEALTHY,  5. triages a sample incident.
set -euo pipefail
cd "$(dirname "$0")"

echo "== Incident Triage - one-click deploy =="

# 1. Docker must be installed and running.
if ! docker info >/dev/null 2>&1; then
  echo "ERROR: Docker is not available/running. Install Docker and start it, then retry." >&2
  exit 1
fi

# 2. Ensure an Anthropic API key is available (secret file preferred, .env fallback).
mkdir -p secrets
SECRET_FILE="secrets/anthropic_api_key.txt"

env_has_key() { [ -f .env ] && grep -Eq '^[[:space:]]*ANTHROPIC_API_KEY[[:space:]]*=[[:space:]]*[^[:space:]]' .env; }
secret_has_content() { [ -f "$SECRET_FILE" ] && [ -n "$(tr -d '[:space:]' < "$SECRET_FILE")" ]; }

if ! secret_has_content && ! env_has_key; then
  echo "No Anthropic API key found in secrets/anthropic_api_key.txt or .env."
  read -r -s -p "Paste your Anthropic API key (input hidden): " KEY; echo
  [ -n "${KEY}" ] || { echo "No key entered. Aborting." >&2; exit 1; }
  printf '%s' "$KEY" > "$SECRET_FILE"
  echo "Saved key to $SECRET_FILE (git-ignored)."
elif [ ! -f "$SECRET_FILE" ]; then
  : > "$SECRET_FILE"   # empty file so the compose secret mount resolves (using .env fallback)
fi

# 3. Build both images (first run downloads Maven dependencies).
echo "Building images (first run downloads dependencies, this can take a few minutes)..."
docker compose build

# 4. Start llm-agent and wait until healthy (enforces deploy ordering).
echo "Starting llm-agent and waiting for it to become healthy..."
docker compose up -d --wait llm-agent

# 5. Run the orchestrator against a sample incident.
echo
echo "== Triaging samples/inc-101.txt =="
echo
docker compose run --rm orchestrator --file /app/samples/inc-101.txt
echo
echo "Done. Triage another incident, e.g.:"
echo "  ./run.sh --file /app/samples/inc-102.txt"
echo "  ./run.sh --text \"auth-service returns 401 invalid token signatures\""
