# Bot de aniversários WhatsApp

Aplicação pessoal em Java 21 / Spring Boot que recebe eventos do WAHA, carrega os aniversários administrados num CSV para o H2 local e envia uma mensagem diária às 08:00 (Europe/Lisbon).

## Requisitos

- Java 21
- Docker com Docker Compose
- Maven (ou o Maven Wrapper incluído)

## Configuração

1. Inicie o WAHA: `docker compose up -d`. O Dashboard usa as credenciais locais `admin` / `birthdaybot-local-2026`; a chave da API é `dev-waha-api-key-change-this`.
2. Crie a sessão inicial:

   ```bash
   curl -X POST "http://localhost:3000/api/sessions" \
     -H "X-Api-Key: dev-waha-api-key-change-this" \
     -H "Content-Type: application/json" \
     -d '{"name":"default","start":true}'
   ```

3. Abra `http://localhost:3000/dashboard`, use a chave `dev-waha-api-key-change-this` e leia o QR code com a conta secundária.
4. Liste os grupos ligados:

   ```bash
   curl "http://localhost:3000/api/default/groups" \
     -H "X-Api-Key: dev-waha-api-key-change-this"
   ```

   Copie o `id` do grupo pretendido (termina em `@g.us`) para `app.waha.group-id` em `src/main/resources/application.properties`, substituindo `CHANGE_ME@g.us`.
5. Execute `BdayBotWhatsAppApplication` no IntelliJ IDEA ou `./mvnw spring-boot:run`.

O WAHA envia os eventos para `http://host.docker.internal:8080/webhook`. O `compose.yaml` cria esse nome de host no Linux e persiste os dados da sessão num volume Docker. A base H2 é guardada em `./data/birthdays.mv.db`.

O Compose usa credenciais locais de desenvolvimento para simplificar o arranque. Antes de expor o WAHA a outra rede, defina credenciais próprias para o Dashboard, a chave de API e o segredo do webhook. Se usar um ficheiro `.env`, copie `.env.example` para `.env`; o Spring Boot executado no IntelliJ não carrega `.env` automaticamente.

## Lista de aniversários (admin)

O admin mantém a lista no ficheiro `aniversariantes.csv`, na pasta principal do projeto. Cada linha tem o identificador WhatsApp do participante, o nome e a data:

```csv
whatsappId;nome;data
351912345678@c.us;Ana Silva;25/04
987654321012345@lid;João Costa;03/11
```

Usa o ID exato do participante devolvido pelo WAHA (pode terminar em `@c.us` ou `@lid`). Para o obter, executa:

```bash
curl "http://localhost:3000/api/default/groups/ID_DO_GRUPO%40g.us/participants/v2" \
  -H "X-Api-Key: dev-waha-api-key-change-this"
```

Edita o CSV e reinicia a aplicação para carregar a lista atualizada. O cabeçalho é obrigatório; a data deve estar em `DD/MM`. Linhas iniciadas por `#` são comentários. Ao arrancar, o CSV substitui integralmente a lista na base de dados: remover alguém do ficheiro também remove o respetivo registo.

No grupo, `!ajuda` explica que a lista é gerida pelo admin. Se alguém enviar `!anos` ou `!aniversario`, o bot indica que deve falar com o admin; esses comandos não criam nem alteram registos.

O webhook ignora mensagens do próprio bot, IDs repetidos e mensagens com mais de cinco minutos. O ID de mensagem processado e a lista importada ficam guardados no H2.

Todos os dias às 08:00, a aplicação consulta os participantes atuais do grupo e envia uma mensagem única, mencionando apenas os aniversariantes que ainda pertencem ao grupo. Para grupos com IDs privados `@lid`, resolve o número de telefone através da API de LIDs do WAHA, necessário para que a menção seja apresentada corretamente. Se o WAHA não tiver esse mapeamento, a execução falha de forma explícita e o erro aparece nos logs.

A data da execução diária fica persistida para impedir envios duplicados após reinícios; se o WAHA falhar nessa execução, o erro fica registado nos logs e não há uma segunda tentativa no mesmo dia.

## Verificação rápida

Depois de iniciar o serviço e ligar o WhatsApp:

```bash
curl "http://localhost:3000/api/default/groups/ID_DO_GRUPO%40g.us/participants/v2" \
  -H "X-Api-Key: dev-waha-api-key-change-this"
```

Envie `!ajuda` e depois `!anos 25/04` no grupo. Para testar o formato inválido, envie `!anos 31/02`.
