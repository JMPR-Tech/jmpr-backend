### Jumper Guard — Backend

API do Jumper Guard em Java 21 + Spring Boot 4.

O Jumper Guard é uma conta digital simulada que protege os clientes contra golpes no Pix. Cada Pix enviado passa por uma análise de risco feita por um modelo de Machine Learning (repositório `jmpr-ml`). Quando o risco é alto, a **Pausa Preventiva** segura a transferência antes do envio: o dinheiro continua na conta e o cliente revisa com calma se confirma ou cancela. O cliente também pode ligar um modo de proteção por horário, e conta com um assistente virtual (IA) que tira dúvidas sobre Pix e golpes, sem nunca executar operações.

Este repositório é o backend: cadastro de clientes, contas, depósitos, Pix com análise de risco e o assistente.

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