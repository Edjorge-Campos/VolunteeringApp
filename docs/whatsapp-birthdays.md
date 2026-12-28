# Aniversários Automáticos no WhatsApp

Esta integração liga a app Android (**VolunteeringApp**) ao serviço **Spring Boot + WAHA** em `whatsapp-bot/` através do **Cloud Firestore**, para que o administrador possa configurar e gerir tudo diretamente na app sem usar terminal, `.env` ou comandos `curl`.

## Fluxo diário (100% na App Android)

1. Na app Android, abra **Aniversários → Configurar WhatsApp**.
2. **Ligue a conta WhatsApp** usando uma das duas opções:
   - **Código por telemóvel** (gera um código de 8 dígitos para introduzir no WhatsApp em *Definições → Dispositivos associados → Associar com número de telefone*);
   - **Ler QR Code** (mostrado diretamente na app com fundo branco para leitura rápida).
3. **Escolha o grupo de voluntários** numa lista simples pelo nome (sem copiar IDs `@g.us`).
4. Clique em **Enviar mensagem de teste** para confirmar que tudo funciona.
5. No ecrã **Aniversários**, adicione aniversariantes escolhendo diretamente **Do grupo** (membros sincronizados do WhatsApp) ou **Dos contactos** do telemóvel, e selecione a data no calendário.
6. Todos os dias às `08:00` (`Europe/Lisbon`), o `whatsapp-bot` lê os aniversariantes ativos na coleção `aniversarios`, verifica os membros atuais do grupo via WAHA e envia os parabéns com menções no grupo. O estado fica visível em `whatsapp_logs/{YYYY-MM-DD}` e no topo do ecrã de aniversários.

## Instalação única do servidor local

### 1. Publicar as regras do Firestore

```bash
firebase deploy --only firestore:rules
```

### 2. Guardar a chave Service Account do Firebase

1. Na consola Firebase: **Project Settings → Service accounts → Generate new private key**.
2. Guarde o ficheiro como `whatsapp-bot/firebase-service-account.json` (já está no `.gitignore`; **nunca** o coloque dentro de `app/`).

### 3. Iniciar tudo com um único comando

```bash
cd whatsapp-bot
./iniciar.sh
```

O script `iniciar.sh` gera automaticamente o `.env` com chaves aleatórias seguras (com permissões `600`), compila o bot e inicia **WAHA + whatsapp-bot** em Docker Compose. Para parar o serviço:

```bash
cd whatsapp-bot
./parar.sh
```
