# whatsapp-bot

Serviço Spring Boot (Java 21) + WAHA que lê os aniversários no Firestore e envia as mensagens no grupo de WhatsApp configurado na **VolunteeringApp**.

## Requisitos

- Docker + Docker Compose
- `firebase-service-account.json` colocado nesta pasta (Consola Firebase → *Definições do projeto* → *Contas de serviço* → *Gerar nova chave privada*)

## Arrancar e parar

```bash
./iniciar.sh
```

Na primeira execução é gerado um `.env` local e sobem os contentores (`waha`, `postgres` e `bot`). Depois basta abrir **Aniversários → Configurar WhatsApp** na app Android, associar a conta por código ou QR Code, escolher o grupo e enviar uma mensagem de teste.

Para parar mantendo os volumes e a sessão:

```bash
./parar.sh
```

## Notas de funcionamento

- A app e o bot sincronizam estado e comandos em `whatsapp_config` (`status`, `settings`, `command`), acessível apenas a admins em `firestore.rules`.
- Uma lease no Firestore evita que duas instâncias do bot controlem a sessão WAHA ao mesmo tempo, e o PostgreSQL guarda os envios diários e webhooks já processados.
- Comandos com mais de 5 minutos ou `requestId` repetido são ignorados.
- Às `08:00` (`Europe/Lisbon`) o bot verifica os aniversários ativos em `aniversarios`, envia a mensagem no grupo e grava o resumo em `whatsapp_logs/{YYYY-MM-DD}`.
- Se precisares de migrar dados antigos do volume H2 `bot_data`, define `LEGACY_H2_MIGRATION_ENABLED=true` no `.env` num arranque e volta a pôr `false` a seguir.
- Também existe modo local por CSV (`BIRTHDAYS_SOURCE=csv` e `FIREBASE_ENABLED=false`).

## Testes

```bash
./mvnw test
```
