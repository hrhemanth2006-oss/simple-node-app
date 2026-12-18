#!/data/data/com.termux/files/usr/bin/bash

pids="$(pgrep -f '[n]ode dist/index.js' || true)"

if [ -n "$pids" ]; then
    while IFS= read -r pid; do
        kill "$pid" 2>/dev/null || true
    done <<< "$pids"
fi
