### Jumper Guard — Backend

API do Jumper Guard em Java 21 + Spring Boot 4.

O Jumper Guard é uma conta digital simulada que protege os clientes contra golpes no Pix. Cada Pix enviado passa por uma análise de risco feita por um modelo de Machine Learning (repositório `jmpr-ml`). Quando o risco é alto, a **Pausa Preventiva** segura a transferência antes do envio: o dinheiro continua na conta e o cliente revisa com calma se confirma ou cancela. O cliente também pode ligar um modo de proteção por horário, e conta com um assistente virtual (IA) que tira dúvidas sobre Pix e golpes, sem nunca executar operações.

Este repositório é o backend: cadastro de clientes, login, contas, depósitos, Pix com análise de risco, extrato de movimentações e o assistente.

#### Como rodar

**Requisitos:** JDK 21 e PostgreSQL 16. O jeito mais simples de ter o PostgreSQL é pelo Docker. Não precisa instalar o Maven: o projeto usa o `mvnw`.

**1. Subir o banco** (só na primeira vez; depois, `docker start jumperguard-db`):

    docker run --name jumperguard-db -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=jumperguard -p 5432:5432 -d postgres:16

Sem Docker: num PostgreSQL instalado na máquina, crie um banco chamado `jumperguard`. As tabelas são criadas pela aplicação ao subir.

**2. Conferir as variáveis do banco.** Se o banco foi criado com o comando acima, não precisa configurar nada: os valores padrão já funcionam. Caso contrário, defina:

| Variável | Padrão | Para que serve |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/jumperguard` | endereço do banco |
| `DB_USERNAME` | `postgres` | usuário do banco |
| `DB_PASSWORD` | `postgres` | senha do banco |

**3. Subir a API:**

    ./mvnw spring-boot:run        # Linux/Mac
    .\mvnw.cmd spring-boot:run    # Windows

**4. Conferir:**

- Health: http://localhost:8080/actuator/health (deve mostrar `"status":"UP"`)
- Swagger: http://localhost:8080/swagger-ui.html

Se a porta 8080 estiver ocupada, suba em outra porta. No PowerShell, as aspas são obrigatórias:

    ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081          # Linux/Mac
    .\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"    # Windows

Se aparecer `Connection to localhost:5432 refused`, o banco não está rodando: volte ao passo 1.

#### Testes

Os testes usam um banco separado, `jumperguard_test`, no mesmo PostgreSQL (porta 5432). As tabelas são recriadas a cada execução.

Criar o banco de testes (só na primeira vez):

    docker exec jumperguard-db psql -U postgres -c "CREATE DATABASE jumperguard_test;"

Rodar (a senha do banco precisa estar em `DB_PASSWORD`):

    DB_PASSWORD=postgres ./mvnw test                    # Linux/Mac
    $env:DB_PASSWORD="postgres"; .\mvnw.cmd test         # Windows (PowerShell)

Os testes não precisam da chave do Groq nem de internet.

#### Análise de risco do Pix (Machine Learning)

Por padrão, a API usa o **modelo de verdade**, chamando a API de ML publicada no Render (`https://jumperguard-ml.onrender.com`). Se ela estiver dormindo, o primeiro Pix pode demorar enquanto ela acorda. Se ela estiver fora do ar, a criação do Pix responde 503: falha na análise nunca vira risco baixo (RN23).

As variáveis abaixo mudam esse comportamento:

| Variável | Valor | Para que serve |
|---|---|---|
| `ML_CLASSIFICADOR` | `real` (padrão) ou `mock` | `mock` troca a API de ML por um **classificador simulado**, para rodar o backend sem internet |
| `PIX_RISCO_MOCK` | `BAIXO` (padrão) ou `ALTO` | risco devolvido pelo classificador simulado; com `ALTO` dá para ver a Pausa Preventiva acontecer |
| `ML_API_URL` | `http://localhost:8000` | endereço da API de ML, sem caminho no final (a API chama `/api/v1/analise-risco`); use para apontar para o `jmpr-ml` rodando na máquina |

### Estrutura

Pacotes por camada, dentro de `com.jumperguard`:

| Pacote | O que tem |
|---|---|
| `controller` | rotas da API (`ClienteController`, `LoginController`, `ContaController`, `DepositoController`, `PixController`, `MovimentacaoController`, `AssistenteController`) |
| `service` | regras de negócio, incluindo a classificação de risco do Pix |
| `repository` | acesso ao banco com Spring Data JPA |
| `model` | entidades JPA e enums |
| `dto` | objetos de entrada e saída da API |
| `mapper` | conversão entre entidades e DTOs |
| `client` | integrações externas: API de ML (`MlClient`) e Groq (`GroqModeloLinguagemClient`) |
| `exception` | exceções e `GlobalExceptionHandler`, que padroniza as respostas de erro |
| `config` | configurações de segurança e do cliente HTTP |
| `generator` | geração do número da conta |

### Login e sessão

O login usa **sessão no servidor**: depois de entrar, a API devolve o cookie `JSESSIONID` (HttpOnly), que o navegador envia nas próximas chamadas. A senha é guardada com BCrypt.

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/auth/login` | Corpo: `email` e `senha`. Responde com os dados do cliente e cria a sessão. E-mail ou senha errados respondem **401**; campos vazios, **400** |
| GET | `/api/auth/me` | Cliente da sessão atual. Sem sessão ou com sessão expirada, responde **401** |
| POST | `/api/auth/logout` | Encerra a sessão. Responde **204** |

A sessão expira depois de 30 minutos sem uso (padrão do servidor) e fica na memória da aplicação: quando o serviço reinicia ou dorme no Render, todos precisam entrar de novo.

**Limitação conhecida:** as demais rotas ainda não exigem sessão e recebem o cliente ou a conta por parâmetro (`clienteId`, `contaId`). O próximo passo é a API usar o cliente da sessão (ou de um token JWT) e recusar o acesso a dados de outro cliente.

### Extrato (movimentações)

Cada depósito gera uma movimentação `DEPOSITO`. Cada Pix concluído gera duas: `PIX_ENVIADO` na conta de origem e `PIX_RECEBIDO` na de destino, gravadas na mesma transação que move o saldo. Pix pendente ou cancelado não entra no extrato. Não há rotas para criar, alterar ou apagar movimentações.

| Método | Rota | Descrição |
|---|---|---|
| GET | `/api/movimentacoes?contaId=...` | Extrato da conta, do mais recente ao mais antigo. Filtros opcionais: `tipo`, `dataInicio` e `dataFim` (formato `AAAA-MM-DD`) |
| GET | `/api/movimentacoes/{id}?contaId=...` | Uma movimentação; responde 404 se ela não for da conta informada |

### Assistente virtual (Jumper)

Assistente de IA com Spring AI + Groq. Tira dúvidas sobre Pix, golpes e Pausa Preventiva, com memória das últimas 10 mensagens da conversa. **Nunca executa operações** (RN16) e **não usa idade como critério de risco** (RN17).

**Configuração:** a chave do Groq fica **somente** na variável de ambiente `GROQ_API_KEY` (crie em console.groq.com). Nunca coloque a chave em arquivos do projeto. O Spring Boot **não lê arquivos `.env`**: a variável precisa existir no terminal ou na IDE que sobe a aplicação. O `env.example` lista as variáveis usadas, só como referência.

Windows (PowerShell), vale para o terminal aberto:

    $env:GROQ_API_KEY="sua_chave"
    .\mvnw.cmd spring-boot:run

Linux/Mac:

    export GROQ_API_KEY=sua_chave
    ./mvnw spring-boot:run

IntelliJ: **Run → Edit Configurations…** → selecione a aplicação → **Environment variables** → adicione `GROQ_API_KEY=sua_chave`.

VS Code: no `.vscode/launch.json`, dentro da configuração da aplicação, adicione `"env": { "GROQ_API_KEY": "sua_chave" }` (a pasta `.vscode/` já está no `.gitignore`).

Sem a chave, a aplicação sobe normalmente e o chat responde 502 com uma mensagem explicativa. Modelo padrão: `openai/gpt-oss-120b` (pode ser trocado com `GROQ_MODEL`).

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/assistente/chat` | Envia mensagem. Corpo: `clienteId` (obrigatório), `conversaId` (opcional, para continuar a conversa) e `mensagem` |
| GET | `/api/assistente/conversas?clienteId=...` | Lista as conversas do cliente, da mais recente para a mais antiga |
| GET | `/api/assistente/conversas/{id}?clienteId=...` | Mostra a conversa com as mensagens |

Cada conversa pertence a um cliente. Uma conversa de outro cliente responde **404**, tanto na consulta quanto ao tentar continuá-la, sem revelar que ela existe. Cliente inexistente também responde 404, e a falta do `clienteId` responde 400. Conversas antigas, criadas antes do vínculo e sem cliente, não aparecem para ninguém. Mesmo com o login, o `clienteId` ainda vem por parâmetro (ver [Login e sessão](#login-e-sessão)).


### Deploy (Render + Neon)

O backend roda no Render a partir do `Dockerfile`, com o perfil `prod`. O banco é PostgreSQL no Neon.

**Ambientes:**

| Ambiente | Branch | Backend |
|---|---|---|
| Produção | `main` | `jumperguard-backend` |
| Homologação | `develop` | `jumperguard-backend-hml` |

**Endereços:**

| Serviço | URL |
|---|---|
| Swagger do backend (produção) | https://jumperguard-backend.onrender.com/swagger-ui/index.html |
| Health do backend (produção) | https://jumperguard-backend.onrender.com/actuator/health |
| Swagger do backend (homologação) | https://jumperguard-backend-hml.onrender.com/swagger-ui/index.html |
| Health do backend (homologação) | https://jumperguard-backend-hml.onrender.com/actuator/health |
| Swagger da API de ML | https://jumperguard-ml.onrender.com/docs |
| Front | https://jmpr-frontend.vercel.app |

O endereço do backend sem caminho (por exemplo, só `https://jumperguard-backend.onrender.com`) mostra uma página de erro 404: é normal, a API só responde nas rotas `/api/...`, no Swagger e no health.

**Variáveis de ambiente no Render** (Environment do serviço):

| Variável | Exemplo | Observação |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://ep-xxxx.sa-east-1.aws.neon.tech/neondb?sslmode=require` | começa com `jdbc:`, sem usuário e senha, com `sslmode=require` |
| `DB_USERNAME` | `neondb_owner` | usuário do Neon |
| `DB_PASSWORD` | — | senha do Neon (nunca no GitHub) |
| `CORS_ALLOWED_ORIGINS` | `https://jmpr-frontend.vercel.app` | só o domínio oficial do front; se tiver mais de um, separar por vírgula. Não usar `https://*.vercel.app`, que libera qualquer projeto da Vercel |
| `GROQ_API_KEY` | — | chave do Groq para o assistente (nunca no GitHub); sem ela, o chat responde 502 |

**Configuração do serviço no Render:**
1. New → Web Service → conectar o repositório `jmpr-backend`.
2. Runtime: Docker. Branch: a que será publicada.
3. Health Check Path: `/actuator/health`.
4. Cadastrar as variáveis acima e fazer o deploy.

No plano free o serviço "dorme" sem uso e pode levar de 1 a 2 minutos para acordar na primeira requisição. Ao acordar, as sessões abertas antes se perdem.

**Fuso horário:** as datas são gravadas no horário do servidor, que no Render é UTC (3 horas à frente de Brasília). Para gravar no horário de Brasília, cadastre `TZ=America/Sao_Paulo` nas variáveis do serviço.

**Testar o perfil `prod` localmente:**

    SPRING_PROFILES_ACTIVE=prod DB_URL=jdbc:postgresql://localhost:5433/jumperguard DB_USERNAME=jumperguard DB_PASSWORD=sua_senha ./mvnw spring-boot:run
