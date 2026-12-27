#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if ! command -v docker >/dev/null 2>&1; then
    echo "Erro: Docker não está instalado neste computador." >&2
    exit 1
fi

echo "A parar o serviço de WhatsApp (WAHA + Bot)..."
docker compose down
echo "Serviço parado. Os dados da sessão WhatsApp e do bot foram preservados."
