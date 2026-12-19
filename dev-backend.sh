#!/usr/bin/env bash
# Runs the backend for local development (plain HTTP) on port 8081. H2 console: http://localhost:8081/h2-console
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$repo_root"
port=8081

if (echo >"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
  echo "Port $port is already in use (an older backend still running?). Stop it, then run this again." >&2
  exit 1
fi
echo "Backend on http://localhost:$port"
exec ./mvnw spring-boot:run
