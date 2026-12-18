#!/data/data/com.termux/files/usr/bin/bash

cd "$HOME/simple-node-app" || exit 1

if [ -f "$HOME/.config/simple-node-app/gemini.env" ]; then
    source "$HOME/.config/simple-node-app/gemini.env"
fi

if curl -fsS --max-time 2 http://127.0.0.1:3100/health >/dev/null 2>&1; then
    exit 0
fi

if pgrep -f '[n]ode dist/index.js' >/dev/null 2>&1; then
    exit 0
fi

export PORT=3100
nohup npm start >> "$HOME/simple-node-app/backend.log" 2>&1 </dev/null &
