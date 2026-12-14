# Aniversários Automáticos no WhatsApp

Esta integração liga a app Android (**VolunteeringApp**) ao serviço **Spring Boot + WAHA** em `whatsapp-bot/` através do **Cloud Firestore**.

## Fluxo

1. Na app Android (`HomePage` -> **Aniversários**), qualquer utilizador autenticado adiciona um aniversariante (nome, telemóvel ou ID WhatsApp e data `DD/MM`).
2. A app guarda o documento na coleção `aniversarios` do Firestore (com `ativo: true`).
3. Todos os dias às `08:00` (`Europe/Lisbon`), o serviço `whatsapp-bot` consulta os documentos ativos em `aniversarios` para o dia/mês atual, verifica os participantes atuais do grupo via WAHA (incluindo mapeamento `@c.us` <-> `@lid`) e envia a mensagem de parabéns com menções no grupo.
4. O resultado da execução fica registado em `whatsapp_logs/{YYYY-MM-DD}` no Firestore (e também em H2 local para evitar duplicados).

## Configuração passo a passo

### 1. Atualizar as regras do Firestore

```bash
firebase deploy --only firestore:rules
```

### 2. Gerar a chave Service Account do Firebase (apenas para o servidor do bot)

1. Na consola Firebase: **Project Settings > Service accounts > Generate new private key**.
2. Guarda o ficheiro como `whatsapp-bot/firebase-service-account.json` (já está no `.gitignore`; **nunca** o coloques dentro de `app/`).

### 3. Iniciar o WAHA e o Bot

```bash
cd whatsapp-bot
cp .env.example .env
# Edita .env com o WAHA_GROUP_ID do teu grupo (termina em @g.us) e credenciais próprias
docker compose up -d
```

Autentica o WhatsApp no Dashboard do WAHA (`http://localhost:3000/dashboard`), obtém o ID do grupo e arranca o bot:

```bash
FIREBASE_CREDENTIALS_PATH=./firebase-service-account.json \
WAHA_GROUP_ID=SEU_GRUPO@g.us \
./mvnw spring-boot:run
```
