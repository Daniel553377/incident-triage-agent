#!/usr/bin/env bash
# Triage a custom incident once the stack has been deployed.
#   ./run.sh --text "<incident text>"
#   ./run.sh --file /app/samples/inc-102.txt   (files live under /app/samples in the container)
set -euo pipefail
cd "$(dirname "$0")"

if [ "$#" -eq 0 ]; then
  echo 'Usage:'
  echo '  ./run.sh --text "<incident text>"'
  echo '  ./run.sh --file /app/samples/inc-102.txt'
  exit 2
fi

docker compose up -d --wait llm-agent >/dev/null
docker compose run --rm orchestrator "$@"
