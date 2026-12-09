### Jumper Guard — Backend

API do Jumper Guard em Java 21 + Spring Boot 4.

#### Como rodar

Requisito: JDK 21.

```
./mvnw spring-boot:run        # Linux/Mac
.\mvnw.cmd spring-boot:run    # Windows
```

- Health: http://localhost:8080/actuator/health
- Swagger: http://localhost:8080/swagger-ui.html

Se a porta 8080 estiver ocupada:
`./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`

### Estrutura

Pacotes por funcionalidade: `com.jumperguard.<modulo>.<camada>`.
Camadas de cada módulo: `controller`, `service`, `repository`, `dto`, `entity`.
O módulo `cliente` é o modelo.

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
| POST | `/api/assistente/chat` | Envia mensagem (`conversaId` opcional para continuar a conversa) |
| GET | `/api/assistente/conversas` | Lista as conversas |
| GET | `/api/assistente/conversas/{id}` | Mostra a conversa com as mensagens |

### Módulos (pacotes)

Cada módulo é criado no card correspondente, usando exatamente estes nomes:

| Pacote | Card |
|---|---|
| cliente | Cadastro de Clientes |
| conta | Contas Digitais Simuladas |
| deposito | Depósitos Simulados |
| pix | Transferências Pix |
| movimentacao | Histórico e Extrato |
| assistente | Assistente de IA |
| common/exception | Tratamento global de erros |
| config | Configurações (CORS, Swagger) |

### Deploy (Render + Neon)

O backend roda no Render a partir do `Dockerfile`, com o perfil `prod`. O banco é PostgreSQL no Neon.

**Endereços em produção:**

| Serviço | URL |
|---|---|
| Swagger do backend | https://jumperguard-backend.onrender.com/swagger-ui/index.html |
| Health do backend | https://jumperguard-backend.onrender.com/actuator/health |
| Swagger da API de ML | https://jumperguard-ml.onrender.com/docs |
| Front | https://jmpr-frontend.vercel.app |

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

No plano free o serviço "dorme" sem uso e leva de 30 a 60 segundos para acordar na primeira requisição.

**Testar o perfil `prod` localmente:**

    SPRING_PROFILES_ACTIVE=prod DB_URL=jdbc:postgresql://localhost:5433/jumperguard DB_USERNAME=jumperguard DB_PASSWORD=sua_senha ./mvnw spring-boot:run
