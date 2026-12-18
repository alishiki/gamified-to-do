# Tasks: Platform Bootstrap

**Input**: Documentos de design de `/specs/001-platform-bootstrap/`

**Prerequisites**: `plan.md`, `spec.md`, `data-model.md`, `contracts/openapi.yaml` e ADR-0001/0002/0005

**TDD**: para esta feature, criar os testes de integração e contrato antes das implementações correspondentes dos testes `AC-*`.

**Organization**: as tasks estão agrupadas por user story para permitir implementação e validação independentes.

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: reorganizar o repositório e preparar os projetos backend/frontend aprovados

- [ ] T001 Reorganizar `pom.xml` e `src/` existentes em `backend/pom.xml` e `backend/src/`, removendo `org/gamefiedtodo` e mantendo `README.md` e `.specify/` na raiz
- [ ] T002 [P] Instalar o Maven Wrapper 3.9.16 em `backend/mvnw` e `backend/mvnw.cmd`
- [ ] T003 Configurar `backend/pom.xml` com `groupId org.gamifiedtodo`, `artifactId gamified-to-do`, Spring Boot 4.2.0 e Spring Modulith 2.2.0 conforme ADR-0005
- [ ] T004 Criar os seis diretórios de módulo em `backend/src/main/java/org/gamifiedtodo/{identity,tasks,gamification,garden,avatar,shop}/` seguindo ADR-0001
- [ ] T005 [P] Inicializar o scaffold React + TypeScript + Vite em `frontend/` com `package.json`, `package-lock.json`, scripts `lint`, `typecheck` e `build` e versões aprovadas no ADR-0005
- [ ] T006 Criar `.nvmrc` e/ou `engines` em `frontend/package.json` para Node.js 24.15.0 e npm 11.12.1 conforme ADR-0005
- [ ] T007 Preparar a branch padrão `main` e documentar em `specs/001-platform-bootstrap/quickstart.md` a ação manual necessária no GitHub, sem reescrever histórico

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: infraestrutura compartilhada necessária antes de implementar qualquer user story

**⚠️ CRÍTICO**: nenhuma user story pode começar até esta fase ser concluída

- [ ] T008 Criar `backend/src/main/java/org/gamifiedtodo/GamifiedTodoApplication.java` com o pacote base `org.gamifiedtodo`
- [ ] T009 [P] Configurar `backend/src/main/resources/application.yml` com perfil padrão, HikariCP `maximum-pool-size=4`, `minimum-idle=1`, `connection-timeout=15000` e JDBC PostgreSQL conforme ADR-0002
- [ ] T010 [P] Configurar perfis `application-local.yml`, `application-dev.yml`, `application-test.yml` e `application-prod.yml` em `backend/src/main/resources/`
- [ ] T011 Criar `backend/src/main/resources/db/migration/V0001__platform_event_publication.sql` para `event_publication`, citando explicitamente no mesmo arquivo os campos canônicos de `data-model.md`: `event_publication.id`, `event_publication.listener_id`, `event_publication.event_type`, `event_publication.serialized_event`, `event_publication.publication_date`, `event_publication.completion_date`, `event_publication.status`, `event_publication.completion_attempts` e `event_publication.last_resubmission_date`
- [ ] T012 Desativar a inicialização automática do schema do Spring Modulith em `backend/src/main/resources/application.yml` via `spring.modulith.events.jdbc.schema-initialization.enabled=false`
- [ ] T013 [P] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/GlobalExceptionHandler.java` com `@RestControllerAdvice`, `ProblemDetail` RFC 9457 e mensagens em português sem detalhes internos
- [ ] T014 [P] Configurar `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java` com CORS por `APP_ALLOWED_ORIGINS`, allowlist de endpoints públicos e `.anyRequest().denyAll()` conforme FR-005
- [ ] T015 [P] Configurar metadados springdoc PT-BR em `backend/src/main/resources/application.yml` e desabilitar OpenAPI/Swagger em `prod`
- [ ] T016 [P] Configurar Actuator apenas para `/actuator/health`, `show-details: never` e prontidão PostgreSQL em `backend/src/main/resources/application.yml`
- [ ] T017 [P] Configurar fail-fast das variáveis obrigatórias de produção em `backend/src/main/resources/application-prod.yml` sem credenciais hardcoded

**Checkpoint**: Fundamentos prontos — todas as user stories podem começar.

---

## Phase 3: User Story 1 - Estrutura Modular do Backend com Saúde da API (Priority: P1) 🎯 MVP

**Goal**: entregar backend modular, persistência técnica Flyway, health, segurança, CORS e OpenAPI independentes.

**Independent Test**: executar `./mvnw.cmd -B verify` em `backend/` com PostgreSQL real e validar módulos, migração, health, `403/404`, CORS, OpenAPI e perfil `prod`.

### Testes para User Story 1 (TDD) ⚠️

- [ ] T018 [P] [US1] Criar `backend/src/test/java/org/gamifiedtodo/ModularityTests.java` referenciando `AC-002` e verificando `ApplicationModules.of(GamifiedTodoApplication.class).verify()`
- [ ] T019 [P] [US1] Criar teste de integração AC-001/AC-003 em `backend/src/test/java/org/gamifiedtodo/PlatformBootstrapIntegrationTests.java` para build, Flyway, `event_publication` e isolamento da tabela técnica
- [ ] T020 [P] [US1] Criar testes MVC de AC-004 em `backend/src/test/java/org/gamifiedtodo/shared/web/ProblemDetailIntegrationTests.java` para `/api/v1/health`, rota não liberada `403` e `404` com `application/problem+json`
- [ ] T021 [P] [US1] Criar testes de AC-005 em `backend/src/test/java/org/gamifiedtodo/shared/web/OpenApiIntegrationTests.java`: validar `/v3/api-docs` com `200` e `application/json`; confirmar que as respostas `400`, `403`, `404` e `500` documentam `application/problem+json` e referenciam o schema `ProblemDetail` com os campos `type`, `title`, `status`, `detail` e `instance`; em `prod`, confirmar `403`, `application/problem+json` e campos RFC 9457 no bloqueio de `/v3/api-docs` e Swagger.
- [ ] T022 [P] [US1] Criar teste de AC-006 em `backend/src/test/java/org/gamifiedtodo/shared/web/CorsIntegrationTests.java` que valide no preflight a origem exata permitida, rejeição de origem não autorizada, `Access-Control-Allow-Credentials: true` para a permitida e ausência de `*` em todos os cabeçalhos `Access-Control-*` aplicáveis.
- [ ] T023 [P] [US1] Criar teste de AC-007 em `backend/src/test/java/org/gamifiedtodo/shared/web/ProductionConfigurationTests.java` para fail-fast com variáveis obrigatórias ausentes

### Implementação para User Story 1

- [ ] T024 [P] [US1] Implementar os pacotes públicos e `.internal` vazios dos seis módulos em `backend/src/main/java/org/gamifiedtodo/{identity,tasks,gamification,garden,avatar,shop}/` sem interfaces `1:1` especulativas
- [ ] T025 [P] [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/ApiHealthResponse.java` como record com `status` e `service`
- [ ] T026 [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/HealthController.java` com `GET /api/v1/health` sem consulta ao PostgreSQL e payload de AC-003
- [ ] T027 [P] [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/ProblemDetailAccessDeniedHandler.java` delegando o mesmo formatador RFC 9457 usado pelo `GlobalExceptionHandler`
- [ ] T028 [P] [US1] Completar a configuração do Spring Security em `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java` para permitir somente os endpoints públicos definidos por AC-004/AC-005
- [ ] T029 [P] [US1] Configurar CORS exato em `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java` com `APP_ALLOWED_ORIGINS` e `allowCredentials=true`
- [ ] T030 [P] [US1] Atualizar `specs/001-platform-bootstrap/contracts/openapi.yaml` documentando os endpoints de saúde e respostas `400`, `403`, `404` e `500`, cada uma com `Content-Type: application/problem+json` e referência ao schema reutilizável `ProblemDetail` (campos `type`, `title`, `status`, `detail`, `instance`); manter nomes/campos e exemplos sintéticos em inglês, descrições em PT-BR e alinhar o contrato às asserções de AC-005.
- [ ] T031 [US1] Validar a migração `V0001__platform_event_publication.sql` contra PostgreSQL real e o DDL compatível com Spring Modulith 2.2.0, sem criar tabelas de negócio
- [ ] T032 [US1] Ajustar `backend/pom.xml` e a configuração Flyway/JDBC para que `./mvnw.cmd -B verify` passe com PostgreSQL real
- [ ] T033 [US1] Executar `backend/mvnw.cmd -B verify` e corrigir falhas dos testes AC-001 a AC-007

**Checkpoint**: US1 concluída — o backend pode ser validado independentemente.

---

## Phase 4: User Story 2 - Frontend Inicial com Resiliência a Cold Start (Priority: P2)

**Goal**: entregar scaffold React funcional com chamada leve de health e feedback de cold start.

**Independent Test**: executar `npm.cmd ci && npm.cmd run lint && npm.cmd run typecheck && npm.cmd run build` em `frontend/`; simular atraso, 502/503 e rede indisponível, depois `200` com `UP`.

### Implementação para User Story 2

- [ ] T034 [P] [US2] Criar `frontend/src/services/apiHealth.ts` tipado com `VITE_API_BASE_URL` e `GET /api/v1/health`
- [ ] T035 [P] [US2] Criar componentes iniciais em `frontend/src/components/` para o estado conectado e o estado acolhedor de cold start
- [ ] T036 [US2] Implementar `frontend/src/App.tsx` com detecção de timeout/rede/502/503, banner `role="status"`/`aria-live="polite"` em PT-BR e retry com backoff limitado
- [ ] T037 [US2] Implementar botão manual de tentativa novamente em `frontend/src/components/` sem dados pessoais ou regras de negócio simuladas
- [ ] T038 [US2] Configurar `frontend/src/styles/` e `frontend/index.html` para uma tela inicial limpa do “Jardim de Tarefas”
- [ ] T039 [P] [US2] Configurar `frontend/.env.example` com `VITE_API_BASE_URL` sintética/local e sem credenciais
- [ ] T040 [US2] Executar `npm.cmd ci && npm.cmd run lint && npm.cmd run typecheck && npm.cmd run build` em `frontend/` e corrigir falhas até gerar `frontend/dist/`
- [ ] T041 [US2] Validar AC-009/AC-010 manualmente no navegador local ou preview, incluindo retorno de 200 com `{status:"UP",service:"gamified-to-do"}`

**Checkpoint**: US1 e US2 funcionam independentemente.

---

## Phase 5: User Story 3 - Container, Pipeline CI e Documentação Viva (Priority: P3)

**Goal**: proteger o bootstrap com Docker, CI real, verificações de segurança/dependências e documentação alinhada.

**Independent Test**: construir `backend/Dockerfile`, inspecionar flags/usuário não-root e revisar `ci.yml` em PR para `main`.

### Implementação para User Story 3

- [ ] T042 [US3] Criar `backend/Dockerfile` multi-stage com Zulu Java 25, Maven 3.9.16, usuário não-root e flags JVM obrigatórias
- [ ] T043 [P] [US3] Configurar `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom` no `backend/Dockerfile`
- [ ] T044 [P] [US3] Criar `.github/workflows/ci.yml` disparado em PR e push para `main`; configurar o setup do Node para ler `frontend/.nvmrc` (`24.15.0`) e fixar npm `11.12.1` antes dos passos frontend
- [ ] T045 [US3] Configurar no CI PostgreSQL real como *service container* e executar `cd backend && .\mvnw.cmd -B verify` em runner Windows ou o comando Linux equivalente compatível
- [ ] T046 [P] [US3] Configurar no CI os passos frontend `npm ci`, `npm run lint`, `npm run typecheck` e `npm run build`; antes deles, verificar `node --version` = `v24.15.0` e `npm --version` = `11.12.1`, falhando explicitamente se houver divergência
- [ ] T047 [P] [US3] Fixar `gitleaks` `8.30.1` no CI, instalar o binário oficial e validar a versão executada antes da verificação de segredos
- [ ] T048 [P] [US3] Configurar no CI `npm audit --omit=dev --audit-level=high` e documentar o comportamento para advisory sem fix upstream
- [ ] T049 [P] [US3] Fixar `osv-scanner` `2.8.0` no CI, instalar o binário oficial e validar a versão executada antes de analisar `backend/pom.xml` e `frontend/package-lock.json`
- [ ] T050 [US3] Garantir que nenhuma credencial seja registrada em logs ou arquivos; aceitar apenas GitHub Secrets/Environments no `.github/workflows/ci.yml`
- [ ] T051 [US3] Atualizar `README.md` com árvore backend/frontend, setup Windows, variáveis de ambiente, Docker, CI e status da spec 001
- [ ] T052 [P] [US3] Atualizar `specs/001-platform-bootstrap/quickstart.md` com PostgreSQL local em um comando e passos de setup/teste backend/frontend
- [ ] T053 [US3] Validar `backend/pom.xml` e `frontend/package.json` contra exclusivamente as dependências e versões do ADR-0005
- [ ] T054 [US3] Construir `docker build -t gamified-to-do backend`, inspecionar usuário não-root, flags e ausência de segredos/artefatos de desenvolvimento; iniciar o container com PostgreSQL e variáveis locais de teste disponíveis, iniciar o cronômetro no `docker run` e consultar `http://localhost:18080/api/v1/health` a cada 1 s (timeout por chamada de até 2 s), por no máximo 60 s. Aprovar somente HTTP 200 com `status=UP` e `service=gamified-to-do`; registrar o tempo decorrido, falhar explicitamente ao atingir 60 s e parar/remover o container após o teste.

**Checkpoint**: todas as user stories devem estar entregues e protegidas pelo CI.

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: alinhamento final, limpeza e validação da feature completa

- [ ] T055 [P] Revisar todas as classes em `backend/src/main/java/org/gamifiedtodo/` para SRP, DRY e ausência de interfaces/portas `1:1` especulativas
- [ ] T056 [P] Verificar que o backend não expõe `/actuator/env`, `/actuator/beans`, `/actuator/mappings` ou outros endpoints sensíveis
- [ ] T057 Validar que não existem tabelas de negócio nem dados pessoais na migração `V0001__platform_event_publication.sql`
- [ ] T058 Comparar `README.md`, `specs/001-platform-bootstrap/contracts/openapi.yaml` e implementação backend/frontend; corrigir divergências
- [ ] T059 Executar o fluxo final documentado em `specs/001-platform-bootstrap/quickstart.md` e confirmar os critérios AC-001 a AC-015; para AC-011/SC-003, repetir o teste do container com PostgreSQL disponível, iniciar o cronômetro no `docker run` e fazer polling de `http://localhost:18080/api/v1/health` a cada 1 s (timeout por chamada de até 2 s), por no máximo 60 s. Confirmar HTTP 200 e JSON `{"status":"UP","service":"gamified-to-do"}` antes do limite, registrar o tempo e falhar explicitamente se excedido.

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: pode iniciar imediatamente.
- **Foundational (Phase 2)**: depende da conclusão da Phase 1 e bloqueia todas as user stories.
- **User Stories (Phase 3+)**: dependem da Phase 2; US1, US2 e US3 podem seguir em paralelo depois da fundação.
- **Polish (Phase 6)**: depende da conclusão das três user stories.

### User Story Dependencies

- **US1 (P1)**: sem dependências de outras histórias; base do MVP.
- **US2 (P2)**: depende da fundação e da disponibilidade do contrato de saúde de US1.
- **US3 (P3)**: depende da fundação e valida os artefatos de US1/US2 no CI.

### Within Each User Story

- Testes US1 antes das implementações correspondentes.
- Modelos/configuração antes dos controladores.
- Endpoint antes da integração com documentação.
- História completa antes do próximo checkpoint.

---

## Parallel Example: User Story 1

```text
T018 ModularityTests.java
T019 PlatformBootstrapIntegrationTests.java
T020 ProblemDetailIntegrationTests.java
T021 OpenApiIntegrationTests.java
T022 CorsIntegrationTests.java
T023 ProductionConfigurationTests.java
T024 Pacotes dos seis módulos
T025 ApiHealthResponse.java
T027 ProblemDetailAccessDeniedHandler.java
T028 SecurityConfig.java
T029 CORS em SecurityConfig.java
T030 openapi.yaml
```

## Parallel Example: User Story 2

```text
T034 apiHealth.ts
T035 componentes de estado
T039 .env.example
```

## Parallel Example: User Story 3

```text
T043 JVM flags no Dockerfile
T044 ci.yml
T046 passos frontend no CI
T047 gitleaks
T048 npm audit
T049 osv-scanner
T052 quickstart.md
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Concluir Phase 1: Setup.
2. Concluir Phase 2: Fundacional.
3. Concluir Phase 3: US1.
4. Parar e validar US1 independentemente com PostgreSQL real.
5. Só então iniciar US2 e US3.

### Incremental Delivery

1. Foundation pronta → início seguro do backend.
2. Adicionar US1 → validar API, fronteiras e migração.
3. Adicionar US2 → validar cold start no frontend.
4. Adicionar US3 → validar Docker, CI e documentação.
5. Executar a Phase 6 antes do merge.

### Parallel Team Strategy

- Desenvolvedora A: US1 backend/testes.
- Desenvolvedora B: US2 frontend.
- Desenvolvedora C: US3 Docker/CI/docs.
- Todas compartilham a fundação concluída antes de iniciar.

## Notes

- [P] = arquivos diferentes e sem dependência em tarefa incompleta.
- [US1]/[US2]/[US3] são usados apenas nas fases das respectivas user stories.
- Cada task inclui caminho de arquivo específico.
- Nenhuma dependência ou versão fora do ADR-0005 foi introduzida nesta task list.
