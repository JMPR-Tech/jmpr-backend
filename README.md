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