# Bot de aniversários WhatsApp

Serviço em Java 21 / Spring Boot + WAHA que se liga à **VolunteeringApp** através do **Cloud Firestore**, permitindo que um administrador pouco técnico faça toda a configuração **dentro da app Android** (ligar WhatsApp por código de emparelhamento ou QR Code, escolher o grupo pelo nome, importar membros do grupo e enviar mensagem de teste).

## Requisitos (apenas no computador/servidor local)

- Docker com plugin Docker Compose
- Ficheiro `firebase-service-account.json` colocado nesta pasta (obtido na Consola Firebase → *Definições do projeto* → *Contas de serviço* → *Gerar nova chave privada*)

## Arranque rápido (1 comando)

```bash
./iniciar.sh
```

Na primeira execução, o script cria automaticamente o ficheiro `.env` com chaves aleatórias seguras (`chmod 600`), constrói a imagem Docker do bot e arranca ambos os serviços (`waha` e `bot`).

Depois, abra a **VolunteeringApp**:

1. Vá a **Aniversários → Configurar WhatsApp**.
2. Ligue a conta WhatsApp por **Código por telemóvel** (8 dígitos) ou **Ler QR Code**.
3. Escolha o grupo de voluntários na lista.
4. Toque em **Enviar mensagem de teste** para confirmar.

Para parar o serviço preservando a sessão do WhatsApp e os dados do bot:

```bash
./parar.sh
```

## Funcionamento

- A comunicação entre a app Android e o bot acontece via coleção `whatsapp_config` no Firestore (`status`, `settings`, `command`), protegida por regras exclusivas a administradores em `firestore.rules`.
- O bot publica periodicamente o estado da sessão, QR Code / código de emparelhamento, lista de grupos e participantes do grupo selecionado em `whatsapp_config/status`. Uma lease Firestore garante que apenas uma instância ativa controla a sessão WAHA; outra instância só assume após a lease expirar.
- Os comandos vindos da app (`START_QR`, `REQUEST_PAIRING_CODE`, `REFRESH_GROUPS`, `SEND_TEST_MESSAGE`, `LOGOUT_WHATSAPP`) são deduplicados por `requestId` e ignorados se tiverem mais de 5 minutos, evitando repetições após reinícios.
- O Compose usa PostgreSQL com volume persistente para o claim diário e a deduplicação de webhooks, permitindo partilhar esses registos entre instâncias do bot. A senha é gerada localmente no `.env`.
- Para importar uma instalação anterior que usava o volume H2 `bot_data`, faça primeiro uma cópia de segurança, pare os serviços, defina `LEGACY_H2_MIGRATION_ENABLED=true` no `.env` e inicie uma vez. O importador copia sem sobrescrever dados existentes; depois volte a definir `false`. O Compose encaminha webhooks apenas pela rede interna, pelo que o serviço `bot` pode ser escalado (`docker compose up -d --scale bot=2`); mantenha uma única instância WAHA.
- Os envios de aniversário têm lease e retentativas limitadas (1, 5 e 15 minutos). Se o processo cair depois de iniciar o pedido de envio ao WAHA, o resultado fica marcado como ambíguo e não é repetido automaticamente, evitando mensagens duplicadas.
- Todos os dias às `08:00` (`Europe/Lisbon`), o bot consulta os aniversários ativos no Firestore (`aniversarios`) e envia os parabéns com menções no grupo selecionado, registando o resultado em `whatsapp_logs/{YYYY-MM-DD}`.

## Desenvolvimento e testes

- Executar os testes unitários:
  ```bash
  ./mvnw test
  ```
- Modo legado opcional por CSV: defina `BIRTHDAYS_SOURCE=csv` e `FIREBASE_ENABLED=false` no `.env`.
