# Software Design Document (SDD) — API Bancária

> Documento de Design de Software para uma **API REST de sistema bancário**, 100% back-end, projetada para servir futuramente como núcleo de aplicativos bancários (web e mobile).

- **Projeto:** `apibancaria`
- **Grupo/Pacote:** `gabrielsoares.apibancaria`
- **Versão do documento:** 1.0
- **Data:** 2026-06-30
- **Status:** Proposta inicial

---

## 1. Visão Geral e Objetivo

### 1.1. Objetivo do Sistema
Fornecer uma **API REST** que implemente as operações centrais de um sistema bancário — gestão de clientes, contas, transações financeiras e autenticação — de forma segura, consistente e auditável.

O sistema é **exclusivamente back-end**: não há camada de interface gráfica neste projeto. Toda interação ocorre via HTTP/JSON, permitindo que **qualquer cliente** (aplicativos mobile Android/iOS, SPAs web, outros serviços) consuma a API.

### 1.2. Princípios de Projeto
- **API-first / Contract-first:** o contrato REST é estável e versionado (`/api/v1`), pensado para consumo por apps externos.
- **Stateless:** autenticação via token (JWT); o servidor não mantém sessão. Facilita escalabilidade horizontal e consumo por apps mobile.
- **Consistência financeira:** operações monetárias são atômicas, transacionais e nunca perdem precisão (`BigDecimal`).
- **Segurança por padrão:** todo endpoint sensível exige autenticação/autorização; senhas com hash forte; dados validados na entrada.
- **Auditabilidade:** toda movimentação financeira é registrada de forma imutável.

### 1.3. Fora de Escopo (nesta fase)
- Interface gráfica (front-end) — será construída posteriormente sobre esta API.
- Integração real com bancos/PIX/SPB (será mockada/abstraída).
- Processamento de cartões físicos, ATMs e câmbio.

---

## 2. Stack Tecnológica

A stack abaixo reflete o que já está configurado no `pom.xml` do projeto.

| Camada | Tecnologia | Versão |
|---|---|---|
| Linguagem | Java | 17 |
| Framework | Spring Boot | 3.5.16 |
| Web/REST | Spring Web (MVC) | — |
| Persistência | Spring Data JPA / Hibernate | — |
| Segurança | Spring Security | — |
| Banco de Dados | PostgreSQL | latest |
| Boilerplate | Lombok | — |
| Infra local | Docker Compose (`spring-boot-docker-compose`) | — |
| Testes | JUnit 5, Spring Boot Test, Testcontainers, Spring Security Test | — |
| Build | Maven (wrapper `mvnw`) | — |

**A adicionar durante a execução** (não presentes ainda no `pom.xml`):
- `spring-boot-starter-validation` (Bean Validation / Jakarta Validation)
- Biblioteca JWT (ex.: `io.jsonwebtoken:jjwt`)
- `springdoc-openapi-starter-webmvc-ui` (documentação Swagger/OpenAPI)
- `flyway-core` (versionamento de schema do banco)

---

## 3. Arquitetura

### 3.1. Estilo Arquitetural
Arquitetura em **camadas (layered)**, padrão consolidado para APIs Spring Boot, com separação clara de responsabilidades:

```
┌─────────────────────────────────────────────────────────┐
│  Clientes externos (App Mobile, SPA Web, outros serviços) │
└──────────────────────────┬──────────────────────────────┘
                           │ HTTP/JSON (REST)
┌──────────────────────────▼──────────────────────────────┐
│  Controller Layer  — endpoints REST, validação de entrada │
│  (recebe/retorna DTOs, nunca entidades)                   │
├──────────────────────────────────────────────────────────┤
│  Security Layer    — filtro JWT, autenticação, autorização│
├──────────────────────────────────────────────────────────┤
│  Service Layer     — regras de negócio, transações (@Transactional) │
├──────────────────────────────────────────────────────────┤
│  Repository Layer  — Spring Data JPA, acesso a dados      │
├──────────────────────────────────────────────────────────┤
│  Domain (Entities) — modelo persistente                   │
└──────────────────────────┬──────────────────────────────┘
                           │ JDBC
                  ┌────────▼────────┐
                  │   PostgreSQL    │
                  └─────────────────┘
```

### 3.2. Estrutura de Pacotes Proposta

```
gabrielsoares.apibancaria
├── ApibancariaApplication.java        // bootstrap
├── config/                            // Security, OpenAPI, CORS, beans
├── domain/
│   ├── entity/                        // Cliente, Conta, Transacao, Usuario
│   └── enums/                         // TipoConta, TipoTransacao, StatusConta
├── repository/                        // interfaces Spring Data JPA
├── service/                           // regras de negócio
├── controller/                        // REST controllers (@RestController)
├── dto/
│   ├── request/                       // payloads de entrada
│   └── response/                      // payloads de saída
├── mapper/                            // conversão entity <-> DTO
├── security/                          // JWT, filtros, UserDetailsService
└── exception/                         // handlers globais e exceções de negócio
```

### 3.3. Decisão de "DTO sempre na borda"
Controllers **nunca** expõem entidades JPA diretamente. Toda entrada/saída usa DTOs. Isso protege o modelo interno, evita serialização acidental de dados sensíveis (ex.: hash de senha) e estabiliza o contrato para os futuros apps.

---

## 4. Modelo de Domínio

### 4.1. Entidades Principais

**Usuario** — credenciais de acesso (autenticação).
| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | PK |
| email | String | único, login |
| senhaHash | String | BCrypt, nunca exposto |
| role | Enum | `ROLE_CLIENTE`, `ROLE_ADMIN` |
| ativo | boolean | |

**Cliente** — dados cadastrais do correntista.
| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | PK |
| nomeCompleto | String | |
| cpf | String | único, validado |
| dataNascimento | LocalDate | |
| usuario | Usuario | 1:1 |

**Conta** — conta bancária.
| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | PK |
| numero | String | único, gerado |
| agencia | String | |
| tipo | Enum | `CORRENTE`, `POUPANCA` |
| saldo | BigDecimal | precisão 19,2; nunca negativo (regra de negócio) |
| status | Enum | `ATIVA`, `BLOQUEADA`, `ENCERRADA` |
| cliente | Cliente | N:1 |

**Transacao** — registro imutável de movimentação (livro-razão).
| Campo | Tipo | Observações |
|---|---|---|
| id | UUID | PK |
| tipo | Enum | `DEPOSITO`, `SAQUE`, `TRANSFERENCIA` |
| valor | BigDecimal | > 0 |
| contaOrigem | Conta | nullable (depósito) |
| contaDestino | Conta | nullable (saque) |
| dataHora | Instant | imutável |
| descricao | String | |

### 4.2. Relacionamentos
- `Usuario 1:1 Cliente`
- `Cliente 1:N Conta`
- `Conta 1:N Transacao` (como origem e/ou destino)

### 4.3. Regras de Negócio Centrais
- **RN-01:** Saldo de conta nunca pode ficar negativo. Saque/transferência que viole isso é rejeitado (`SaldoInsuficienteException`).
- **RN-02:** Valor de transação deve ser estritamente positivo.
- **RN-03:** Transferência é atômica: débito na origem e crédito no destino ocorrem na mesma transação de banco (`@Transactional`); falha em qualquer etapa faz rollback total.
- **RN-04:** Apenas contas `ATIVA` aceitam movimentação.
- **RN-05:** Um cliente só pode operar suas próprias contas (autorização por proprietário).
- **RN-06:** Transações são imutáveis — nunca editadas ou apagadas.

---

## 5. Contrato da API (REST)

Base path: `/api/v1`. Formato: JSON. Versionamento por URL para garantir compatibilidade com apps já publicados.

### 5.1. Autenticação
| Método | Endpoint | Descrição | Auth |
|---|---|---|---|
| POST | `/auth/register` | Cria usuário + cliente | Público |
| POST | `/auth/login` | Retorna JWT | Público |

### 5.2. Clientes
| Método | Endpoint | Descrição | Auth |
|---|---|---|---|
| GET | `/clientes/me` | Dados do cliente autenticado | Cliente |
| PUT | `/clientes/me` | Atualiza cadastro | Cliente |
| GET | `/clientes` | Lista clientes | Admin |

### 5.3. Contas
| Método | Endpoint | Descrição | Auth |
|---|---|---|---|
| POST | `/contas` | Abre nova conta | Cliente |
| GET | `/contas` | Lista contas do cliente | Cliente |
| GET | `/contas/{id}` | Detalhe da conta | Dono/Admin |
| GET | `/contas/{id}/saldo` | Consulta saldo | Dono |
| PATCH | `/contas/{id}/status` | Bloqueia/encerra | Admin |

### 5.4. Transações
| Método | Endpoint | Descrição | Auth |
|---|---|---|---|
| POST | `/contas/{id}/depositos` | Depósito | Dono |
| POST | `/contas/{id}/saques` | Saque | Dono |
| POST | `/transferencias` | Transferência entre contas | Dono origem |
| GET | `/contas/{id}/extrato` | Extrato (paginado, filtro por data) | Dono |

### 5.5. Padrão de Resposta de Erro
Resposta de erro consistente (RFC 7807-like), facilitando tratamento no app cliente:
```json
{
  "timestamp": "2026-06-30T12:00:00Z",
  "status": 422,
  "error": "SALDO_INSUFICIENTE",
  "message": "Saldo insuficiente para a operação.",
  "path": "/api/v1/transferencias"
}
```

### 5.6. Convenção de Status HTTP
- `200 OK` / `201 Created` — sucesso.
- `400 Bad Request` — payload inválido (Bean Validation).
- `401 Unauthorized` — token ausente/inválido.
- `403 Forbidden` — sem permissão sobre o recurso.
- `404 Not Found` — recurso inexistente.
- `409 Conflict` — violação de unicidade (CPF/e-mail).
- `422 Unprocessable Entity` — regra de negócio violada (ex.: saldo insuficiente).

---

## 6. Segurança

- **Autenticação:** JWT assinado (HS256/RS256). Login emite token de acesso com expiração curta; payload contém `sub`, `role`, `exp`.
- **Autorização:** `Spring Security` com `SecurityFilterChain` stateless; filtro `OncePerRequestFilter` valida JWT por requisição. Regras por role (`@PreAuthorize`) e por proprietário do recurso.
- **Senhas:** `BCryptPasswordEncoder`.
- **Validação de entrada:** Bean Validation (`@Valid`, `@NotNull`, `@Positive`, `@CPF`, etc.) — defesa contra dados malformados.
- **CORS:** configurado para permitir origens dos futuros apps (web/mobile).
- **Proteção de dados sensíveis:** hash de senha nunca serializado; logs não registram dados sensíveis.
- **HTTPS:** obrigatório em produção (terminação TLS no gateway/proxy).

---

## 7. Persistência e Dados

- **PostgreSQL** como banco relacional (transações ACID — essencial para operações financeiras).
- **Flyway** para versionar o schema (migrations idempotentes e rastreáveis).
- **Valores monetários:** `BigDecimal` mapeado para `NUMERIC(19,2)` — nunca `double`/`float`.
- **IDs:** UUID para não expor sequência/volume de registros aos clientes externos.
- **Concorrência:** controle otimista (`@Version`) nas contas para evitar perda de atualização em movimentações simultâneas.

---

## 8. Observabilidade e Operação

- **Documentação:** OpenAPI/Swagger UI (`springdoc`) — contrato navegável para a equipe de front/mobile.
- **Health/metrics:** Spring Boot Actuator.
- **Logs estruturados:** SLF4J; correlação por request.
- **Ambiente local:** `docker-compose` sobe o PostgreSQL automaticamente via `spring-boot-docker-compose`.

---

## 9. Estratégia de Testes

| Nível | Ferramenta | Alvo |
|---|---|---|
| Unitário | JUnit 5 + Mockito | Services (regras de negócio, RN-01..06) |
| Integração | Spring Boot Test + Testcontainers (PostgreSQL real) | Repositórios e fluxo completo |
| Segurança | Spring Security Test | Acesso por role/proprietário |
| Contrato | MockMvc / WebTestClient | Endpoints REST e status HTTP |

Meta de cobertura mínima na camada de serviço: foco nas regras financeiras críticas.

---

## 10. Preparação para Consumo por Apps

Decisões deste projeto back-end que habilitam os futuros aplicativos bancários:
- Contrato **REST/JSON versionado** e documentado (OpenAPI) → geração de SDKs/clients.
- **Stateless + JWT** → ideal para mobile (sem sessão de servidor).
- **DTOs estáveis** → mudanças internas não quebram o app.
- **CORS configurável** → consumo direto por SPA web.
- **Erros padronizados** → UX de erro consistente no app.

---

## 11. Riscos e Mitigações

| Risco | Impacto | Mitigação |
|---|---|---|
| Condição de corrida em saldo | Alto | Transação atômica + lock otimista (`@Version`) |
| Perda de precisão monetária | Alto | `BigDecimal` + `NUMERIC(19,2)` |
| Vazamento de dados sensíveis | Alto | DTOs, hash, sem logs sensíveis |
| Quebra de contrato para apps | Médio | Versionamento `/v1`, testes de contrato |
| Schema sem controle | Médio | Flyway desde o início |
