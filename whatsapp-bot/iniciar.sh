#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

if ! command -v docker >/dev/null 2>&1; then
    echo "Erro: Docker não está instalado neste computador." >&2
    echo "Instale o Docker Desktop ou Docker Engine e volte a correr ./iniciar.sh." >&2
    exit 1
fi

if ! docker compose version >/dev/null 2>&1; then
    echo "Erro: o plugin 'docker compose' não está disponível." >&2
    echo "Atualize o Docker e volte a correr ./iniciar.sh." >&2
    exit 1
fi

if [ ! -f "firebase-service-account.json" ]; then
    echo "Falta o ficheiro firebase-service-account.json nesta pasta." >&2
    echo "Como obter:" >&2
    echo "  1. Abra a Consola Firebase -> Definições do projeto -> Contas de serviço." >&2
    echo "  2. Clique em 'Gerar nova chave privada'." >&2
    echo "  3. Guarde o ficheiro descarregado como: $(pwd)/firebase-service-account.json" >&2
    exit 1
fi

generate_secret() {
    if command -v openssl >/dev/null 2>&1; then
        openssl rand -hex 24
    else
        od -An -tx1 -N24 /dev/urandom | tr -d ' \n'
    fi
}

if [ ! -f ".env" ]; then
    echo "A criar configuração local (.env) com chaves aleatórias seguras..."
    API_KEY="$(generate_secret)"
    DASH_PASS="$(generate_secret)"
    HOOK_SECRET="$(generate_secret)"
    DB_PASS="$(generate_secret)"
    cat > .env <<EOF
WAHA_API_KEY=${API_KEY}
WAHA_DASHBOARD_USERNAME=admin
WAHA_DASHBOARD_PASSWORD=${DASH_PASS}
WAHA_WEBHOOK_SECRET=${HOOK_SECRET}
BOT_DATABASE_PASSWORD=${DB_PASS}
WAHA_GROUP_ID=
BIRTHDAYS_SOURCE=firestore
FIREBASE_ENABLED=true
FIREBASE_CREDENTIALS_PATH=./firebase-service-account.json
EOF
    chmod 600 .env
fi

if ! grep -q '^BOT_DATABASE_PASSWORD=' .env; then
    printf 'BOT_DATABASE_PASSWORD=%s\n' "$(generate_secret)" >> .env
fi
chmod 600 .env

echo "A iniciar o serviço de WhatsApp (WAHA + Bot)..."
docker compose up -d --build

echo ""
echo "Tudo pronto!"
echo "Agora abra a VolunteeringApp no telemóvel:"
echo "  Aniversários -> Configurar WhatsApp"
echo "Lá pode ligar a conta (código por telemóvel ou QR Code), escolher o grupo e enviar um teste."
