# Plano de Execução — API Bancária

> Plano de implementação derivado do [SDD.md](./SDD.md). Organiza a construção da **API REST bancária** (100% back-end) em fases incrementais e verificáveis, preparando o terreno para os futuros aplicativos bancários.

- **Projeto:** `apibancaria`
- **Data:** 2026-06-30
- **Referência de design:** `SDD.md` v1.0

---

## Como ler este plano
Cada fase tem **objetivo**, **tarefas**, **entregável** e **critério de aceite**. As fases são incrementais: ao final de cada uma, a aplicação compila, sobe e os testes passam. A ordem respeita as dependências técnicas descritas no SDD (seções entre parênteses).

---

## Fase 0 — Fundação e Configuração de Projeto
**Objetivo:** preparar o esqueleto e as dependências que faltam no `pom.xml`. (SDD §2, §3.2)

**Tarefas:**
1. Adicionar dependências ao `pom.xml`:
   - `spring-boot-starter-validation`
   - JWT (`io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson`)
   - `springdoc-openapi-starter-webmvc-ui`
   - `flyway-core`
2. Criar a estrutura de pacotes (`config`, `domain.entity`, `domain.enums`, `repository`, `service`, `controller`, `dto.request`, `dto.response`, `mapper`, `security`, `exception`).
3. Configurar `application.properties` / `application-*.properties`:
   - Datasource PostgreSQL (alinhado ao `compose.yaml`).
   - `spring.jpa.hibernate.ddl-auto=validate` (schema controlado por Flyway).
   - Flyway habilitado.
4. Validar que `docker-compose` sobe o PostgreSQL e a aplicação conecta.

**Entregável:** projeto compila, sobe e conecta ao banco.
**Critério de aceite:** `./mvnw spring-boot:run` inicia sem erros; endpoint `/actuator/health` (se Actuator) responde `UP`.

---

## Fase 1 — Modelo de Domínio e Persistência
**Objetivo:** materializar entidades e schema. (SDD §4, §7)

**Tarefas:**
1. Criar enums: `Role`, `TipoConta`, `StatusConta`, `TipoTransacao`.
2. Criar entidades JPA: `Usuario`, `Cliente`, `Conta`, `Transacao` com relacionamentos (1:1, 1:N) e `@Version` na `Conta`.
3. Mapear `saldo`/`valor` como `BigDecimal` → `NUMERIC(19,2)`; IDs como `UUID`.
4. Criar migrations Flyway (`V1__init_schema.sql`) com tabelas, FKs, índices únicos (CPF, e-mail, número da conta).
5. Criar repositórios Spring Data JPA (`UsuarioRepository`, `ClienteRepository`, `ContaRepository`, `TransacaoRepository`).

**Entregável:** schema versionado e entidades persistíveis.
**Critério de aceite:** teste de integração com Testcontainers cria e lê cada entidade; migrations aplicam sem erro.

---

## Fase 2 — Segurança e Autenticação (JWT)
**Objetivo:** autenticação stateless e base de autorização. (SDD §6, §5.1)

**Tarefas:**
1. Configurar `SecurityFilterChain` stateless; desabilitar sessão; liberar `/auth/**` e Swagger.
2. Implementar `BCryptPasswordEncoder` e `UserDetailsService` sobre `Usuario`.
3. Implementar geração e validação de JWT (`JwtService`) e o filtro `JwtAuthenticationFilter` (`OncePerRequestFilter`).
4. Endpoints `POST /auth/register` (cria `Usuario` + `Cliente`) e `POST /auth/login` (retorna token).
5. DTOs de auth (`RegisterRequest`, `LoginRequest`, `AuthResponse`) com Bean Validation.

**Entregável:** registro e login funcionais retornando JWT.
**Critério de aceite:** login com credenciais válidas retorna token; rota protegida sem token retorna `401`; teste com Spring Security Test cobre os dois casos.

---

## Fase 3 — Gestão de Clientes e Contas
**Objetivo:** CRUD de cliente e abertura/consulta de contas. (SDD §4.1, §5.2, §5.3)

**Tarefas:**
1. `ClienteService` + `ClienteController`: `GET/PUT /clientes/me`, `GET /clientes` (admin).
2. `ContaService` + `ContaController`: abrir conta (`POST /contas`), listar (`GET /contas`), detalhar (`GET /contas/{id}`), consultar saldo (`GET /contas/{id}/saldo`).
3. Geração de número de conta único; conta nasce com saldo zero e status `ATIVA`.
4. Mappers entity↔DTO; nenhuma entidade exposta diretamente.
5. Autorização por proprietário (RN-05) e por role.

**Entregável:** ciclo completo de cliente e conta.
**Critério de aceite:** cliente abre conta e consulta apenas as próprias; acesso a conta de terceiro retorna `403` (teste de segurança).

---

## Fase 4 — Transações Financeiras (núcleo do sistema)
**Objetivo:** implementar movimentações com garantia de consistência. (SDD §4.3, §5.4)

**Tarefas:**
1. `TransacaoService` com métodos `depositar`, `sacar`, `transferir`, todos `@Transactional`.
2. Aplicar regras de negócio:
   - RN-01 saldo nunca negativo → `SaldoInsuficienteException`.
   - RN-02 valor > 0.
   - RN-03 transferência atômica (débito + crédito + 2 registros de transação no mesmo commit).
   - RN-04 apenas conta `ATIVA` movimenta.
3. Registrar `Transacao` imutável a cada operação.
4. Endpoints: `POST /contas/{id}/depositos`, `POST /contas/{id}/saques`, `POST /transferencias`.
5. Extrato paginado com filtro por data: `GET /contas/{id}/extrato`.
6. Controle de concorrência via `@Version` (RN da §7).

**Entregável:** operações bancárias completas e consistentes.
**Critério de aceite:**
- Transferência que excede saldo é rejeitada e **não altera nenhum saldo** (rollback verificado em teste de integração).
- Soma de débitos/créditos confere após operações concorrentes.
- Extrato reflete corretamente as transações.

---

## Fase 5 — Tratamento de Erros e Validação Global
**Objetivo:** respostas de erro padronizadas. (SDD §5.5, §5.6)

**Tarefas:**
1. `@RestControllerAdvice` global tratando: validação (`400`), auth (`401`), autorização (`403`), não encontrado (`404`), conflito de unicidade (`409`), regra de negócio (`422`).
2. Exceções de negócio: `SaldoInsuficienteException`, `ContaInativaException`, `RecursoNaoEncontradoException`, etc.
3. Payload de erro no formato definido no SDD §5.5.

**Entregável:** contrato de erros consistente.
**Critério de aceite:** cada classe de erro retorna o status e corpo esperados (testes de contrato).

---

## Fase 6 — Documentação, Observabilidade e CORS
**Objetivo:** deixar a API pronta para ser consumida por apps. (SDD §8, §10)

**Tarefas:**
1. Configurar OpenAPI/Swagger UI; anotar endpoints e DTOs; documentar esquema de auth (Bearer JWT).
2. Habilitar Spring Boot Actuator (`health`, `info`, `metrics`).
3. Configurar CORS para origens dos futuros apps (web/mobile).
4. Logs estruturados com correlação de request.

**Entregável:** API documentada e observável.
**Critério de aceite:** Swagger UI acessível e permite autenticar + executar um fluxo completo (registrar → login → abrir conta → depositar → transferir → extrato).

---

## Fase 7 — Endurecimento e Qualidade
**Objetivo:** robustez e prontidão para evolução. (SDD §9, §11)

**Tarefas:**
1. Cobertura de testes nas regras financeiras críticas (RN-01..06).
2. Testes de concorrência em saldo (lock otimista).
3. Revisão de segurança: nenhum dado sensível em logs/DTOs; expiração e rotação de token.
4. Configuração de perfis (`dev`, `test`, `prod`); segredos via variáveis de ambiente.
5. (Opcional) Pipeline CI executando `./mvnw verify` com Testcontainers.

**Entregável:** API estável, testada e segura.
**Critério de aceite:** `./mvnw verify` verde; checklist de segurança do SDD §6 atendido.

---

## Resumo de Dependências entre Fases

```
Fase 0  →  Fase 1  →  Fase 2  →  Fase 3  →  Fase 4  →  Fase 5  →  Fase 6  →  Fase 7
(setup)   (domínio)  (auth)    (cliente/  (transações) (erros)   (docs/    (qualidade)
                                contas)                           CORS)
```

A **Fase 4** é o coração do sistema bancário e depende diretamente do domínio (Fase 1), da autenticação (Fase 2) e das contas (Fase 3). As fases 5–7 elevam a qualidade e a prontidão para os aplicativos clientes.

---

## Definition of Done (geral)
Uma fase só é considerada concluída quando:
- ✅ Código compila e a aplicação sobe.
- ✅ Testes da fase (unitários + integração) passam.
- ✅ Sem entidade JPA exposta em endpoint (DTO sempre na borda).
- ✅ Regras de negócio relevantes cobertas por teste.
- ✅ Critério de aceite da fase satisfeito.
