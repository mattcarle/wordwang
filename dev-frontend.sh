#!/usr/bin/env bash
# Runs the Vite dev server on port 5174 (proxying /wordwang/api and /wordwang/ws to the backend from ./dev-backend.sh).
# Open http://localhost:5174/wordwang/
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$repo_root/frontend"

if (echo >/dev/tcp/127.0.0.1/5174) 2>/dev/null; then
  echo "Port 5174 is already in use (frontend already running?). Stop it, then run this again." >&2
  exit 1
fi
[ -d node_modules ] || npm install

echo "Frontend: http://localhost:5174/wordwang/"
exec npm run dev
