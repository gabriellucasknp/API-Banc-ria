# API Bancária — Plataforma de Microserviços

Plataforma back-end bancária RESTful construída com **Java 17+**, **Spring Boot 3.5**, **Spring Cloud Gateway**, **PostgreSQL**, **Flyway** e **RabbitMQ**, estruturada em arquitetura de microserviços com isolamento de bancos de dados, autenticação stateless via JWT, controle de concorrência em operações financeiras e suporte a idempotência.

## Arquitetura

```mermaid
flowchart LR
    Client["Clientes (Web / Mobile)"] --> GW["API Gateway :8080"]
    GW --> Auth["auth-customer-service :8081"]
    GW --> Acc["account-service :8082"]
    GW --> Tx["transaction-service :8083"]
    GW --> Notif["notification-service :8084"]

    Tx -->|HTTP Interno + X-Internal-Key| Acc
    Tx -->|Eventos AMQP| MQ["RabbitMQ :5672"]
    MQ --> Notif

    Auth --> DB1[("PostgreSQL: auth_db")]
    Acc --> DB2[("PostgreSQL: account_db")]
    Tx --> DB3[("PostgreSQL: transaction_db")]
    Notif --> DB4[("PostgreSQL: notification_db")]
```

## Módulos do Projeto

| Módulo | Porta | Responsabilidade |
|---|---|---|
| `common-lib` | — | Exceções de domínio, contratos de eventos, `ApiErrorResponse`, `JwtTokenProvider` e `CpfValidator`. |
| `api-gateway` | `8080` | Roteamento centralizado, validação de JWT na borda e injeção de `X-Correlation-Id`. |
| `auth-customer-service` | `8081` | Cadastro, login, refresh token (JWT + BCrypt) e gestão de perfil de clientes. |
| `account-service` | `8082` | Abertura e gestão de contas (`CHECKING`, `SAVINGS`, `BUSINESS`), saldo e movimentações atômicas com lock pessimista e `@Version`. |
| `transaction-service` | `8083` | Depósitos, saques, transferências, extrato paginado com filtro por período, deduplicação via `Idempotency-Key` e publicação de eventos. |
| `notification-service` | `8084` | Consumo assíncrono de eventos de transações via RabbitMQ e API de notificações do cliente. |

## Principais Recursos Técnicos

- **Database-per-Service** com migrations versionadas via **Flyway** (`V1__*.sql`).
- **Precisão monetária** com `BigDecimal` (`NUMERIC(19,2)`).
- **Consistência em transferências**: bloqueio pessimista em ordem determinística de UUID para prevenção de deadlocks e rollback automático em caso de saldo insuficiente.
- **Idempotência**: suporte ao cabeçalho `Idempotency-Key` em depósitos, saques e transferências.
- **Segurança**: autenticação stateless com JWT (Access + Refresh Token), hash de senhas com BCrypt (fator 12), validação de propriedade de conta e chave interna (`X-Internal-Key`) para chamadas serviço-a-serviço.
- **Observabilidade e Documentação**: Spring Boot Actuator (`/actuator/health`) e Swagger/OpenAPI (`/swagger-ui/index.html`) em cada microserviço.

## Endpoints Principais (via API Gateway `:8080`)

### Autenticação & Clientes
- `POST /api/v1/auth/register` — Cadastrar cliente e usuário
- `POST /api/v1/auth/login` — Autenticar e obter tokens JWT
- `POST /api/v1/auth/refresh` — Renovar access token
- `GET /api/v1/customers/me` — Consultar perfil autenticado
- `PUT /api/v1/customers/me` — Atualizar perfil autenticado

### Contas
- `POST /api/v1/accounts` — Abrir conta bancária
- `GET /api/v1/accounts` — Listar contas do cliente autenticado
- `GET /api/v1/accounts/{id}` — Detalhar conta
- `GET /api/v1/accounts/{id}/balance` — Consultar saldo
- `PATCH /api/v1/accounts/{id}/status` — Alterar status (`ACTIVE`, `BLOCKED`, `CLOSED`)

### Transações
- `POST /api/v1/transactions/deposits` — Realizar depósito (suporta `Idempotency-Key`)
- `POST /api/v1/transactions/withdrawals` — Realizar saque (suporta `Idempotency-Key`)
- `POST /api/v1/transactions/transfers` — Realizar transferência (suporta `Idempotency-Key`)
- `GET /api/v1/transactions/statement/{accountId}` — Extrato paginado (`from`, `to`, `page`, `size`)
- `GET /api/v1/transactions/{id}` — Detalhar comprovante de transação

### Notificações
- `GET /api/v1/notifications` — Listar notificações do cliente
- `PATCH /api/v1/notifications/{id}/read` — Marcar notificação como lida

## Como Executar

### 1. Executar testes automatizados (todos os módulos)
```bash
./mvnw clean test
```

### 2. Subir toda a plataforma com Docker Compose
```bash
docker compose up --build
```

Após subir os containers:
- **API Gateway:** `http://localhost:8080`
- **RabbitMQ Management:** `http://localhost:15672` (`guest` / `guest`)
- **Swagger UI por serviço:** `http://localhost:8081/swagger-ui/index.html` (8081 a 8084)
