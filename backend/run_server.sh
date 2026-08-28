#!/usr/bin/env bash
# ─────────────────────────────────────────────────────────────────────────
# EchoVision AI Backend – one-shot setup & run script
# Usage:  bash run_server.sh [port]   (default port: 8000)
# ─────────────────────────────────────────────────────────────────────────
set -e

PORT="${1:-8000}"
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
VENV_DIR="$SCRIPT_DIR/.venv"

echo "==> EchoVision AI Backend"
echo "    Directory : $SCRIPT_DIR"
echo "    Port      : $PORT"
echo ""

# 1. Create virtual environment if it doesn't exist
if [ ! -d "$VENV_DIR" ]; then
    echo "==> Creating Python virtual environment …"
    python3 -m venv "$VENV_DIR"
fi

# 2. Activate
source "$VENV_DIR/bin/activate"

# 3. Install / upgrade dependencies
echo "==> Installing requirements …"
pip install --upgrade pip -q
pip install -r "$SCRIPT_DIR/requirements.txt" -q

echo ""
echo "==> Starting Django development server on port $PORT …"
echo "    Endpoints:"
echo "      GET  http://0.0.0.0:$PORT/api/health/"
echo "      POST http://0.0.0.0:$PORT/api/face/recognize/"
echo "      POST http://0.0.0.0:$PORT/api/detect/objects/"
echo ""

cd "$SCRIPT_DIR"
python manage.py runserver 0.0.0.0:"$PORT"
