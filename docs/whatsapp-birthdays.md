# WhatsApp Birthdays

O serviço em `whatsapp-bot/` (Spring Boot + WAHA) fala com a app Android através do Firestore, para dar para ligar o WhatsApp e escolher o grupo diretamente na app.

## Configurar na app

1. Abre **Aniversários → Configurar WhatsApp**.
2. Liga a conta WhatsApp por **código de telemóvel** (8 dígitos) ou **QR Code**.
3. Escolhe o grupo de voluntários na lista e envia uma mensagem de teste.
4. No ecrã **Aniversários**, adiciona pessoas a partir dos membros do grupo ou dos contactos do telemóvel.

Todos os dias às `08:00` (`Europe/Lisbon`), o bot verifica `aniversarios` no Firestore e manda os parabéns no grupo, guardando o resultado em `whatsapp_logs/{YYYY-MM-DD}`.

## Correr o servidor local

1. Publica as regras do Firestore:
   ```bash
   firebase deploy --only firestore:rules
   ```
2. Na consola Firebase (**Project Settings → Service accounts → Generate new private key**), guarda a chave em `whatsapp-bot/firebase-service-account.json` (está no `.gitignore`).
3. Arranca o Docker Compose:
   ```bash
   cd whatsapp-bot
   ./iniciar.sh
   ```
   Na primeira vez o script cria o `.env` com as chaves locais e levanta o WAHA + o bot. Para parar: `./parar.sh`.
