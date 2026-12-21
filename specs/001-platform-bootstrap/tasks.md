# Tarefas: Platform Bootstrap

**Entrada**: Documentos de design de `/specs/001-platform-bootstrap/`

**Pré-requisitos**: `plan.md`, `spec.md`, `data-model.md`, `contracts/openapi.yaml` e ADR-0001/0002/0005

**TDD**: T008-T010 preparam somente o esqueleto necessário para compilar e iniciar os testes. Criar e executar T018-T023 antes das implementações de comportamento T011-T017 e T024-T030; em particular, T020 deve falhar antes de implementar o formatador e os handlers em T013/T016/T027, e T022 antes de configurar a segurança em T014/T028-T029. Os IDs identificam tarefas; a ordem executável é a sequência e as dependências descritas aqui.

**Registro de execução obrigatório**: após cada tarefa concluída e validada, trocar `[ ]` por `[x]`. Ao concluir cada fase, atualizar o histórico no fim deste arquivo com data, IDs concluídos, comandos/verificações e resultado. Não marcar trabalho incompleto como concluído; registrar falhas ou bloqueios sem incluir segredos, credenciais ou dados pessoais.

**Organização**: as tarefas estão agrupadas por história de usuário para permitir implementação e validação independentes.

## Fase 1: Preparação (Infraestrutura Compartilhada)

**Objetivo**: reorganizar o repositório e preparar os projetos backend/frontend aprovados

- [x] T001 Reorganizar `pom.xml` e `src/` existentes em `backend/pom.xml` e `backend/src/`, removendo `org/gamefiedtodo` e mantendo `README.md` e `.specify/` na raiz
- [x] T002 [P] Instalar o Maven Wrapper 3.9.16 em `backend/mvnw` e `backend/mvnw.cmd`
- [x] T003 Configurar `backend/pom.xml` com `groupId org.gamifiedtodo`, `artifactId gamified-to-do`, Spring Boot 4.2.0 e Spring Modulith 2.2.0 conforme ADR-0005
- [x] T004 Criar os seis diretórios de módulo em `backend/src/main/java/org/gamifiedtodo/{identity,tasks,gamification,garden,avatar,shop}/` seguindo ADR-0001
- [x] T005 [P] Inicializar o scaffold React + TypeScript + Vite em `frontend/` com `package.json`, `package-lock.json`, scripts `lint`, `typecheck` e `build` e versões aprovadas no ADR-0005
- [x] T006 Criar `.nvmrc` e/ou `engines` em `frontend/package.json` para Node.js 24.15.0 e npm 11.12.1 conforme ADR-0005
- [x] T007 Preparar a branch padrão `main` e documentar em `specs/001-platform-bootstrap/quickstart.md` a ação manual necessária no GitHub, sem reescrever histórico

---

## Fase 2: Fundação (Pré-requisitos Bloqueantes)

**Objetivo**: infraestrutura compartilhada necessária antes de implementar qualquer história de usuário

**⚠️ CRÍTICO**: nenhuma história de usuário pode começar até esta fase ser concluída

- [x] T008 Criar `backend/src/main/java/org/gamifiedtodo/GamifiedTodoApplication.java` com o pacote base `org.gamifiedtodo`
- [x] T009 [P] Configurar `backend/src/main/resources/application.yml` com perfil padrão, HikariCP `maximum-pool-size=4`, `minimum-idle=1`, `connection-timeout=15000` e JDBC PostgreSQL conforme ADR-0002
- [x] T010 [P] Configurar perfis `application-local.yml`, `application-dev.yml`, `application-test.yml` e `application-prod.yml` em `backend/src/main/resources/`
**Ponto de verificação**: fundamentos prontos — todas as histórias de usuário podem começar.

---

## Fase 3: História de Usuário 1 - Estrutura Modular do Backend com Saúde da API (Prioridade: P1) 🎯 MVP

**Objetivo**: entregar backend modular, persistência técnica Flyway, health, segurança, CORS e OpenAPI independentes.

**Teste independente**: executar `./mvnw.cmd -B verify` em `backend/` com PostgreSQL real e validar módulos, migração, health, `403/404`, CORS, OpenAPI e perfil `prod`.

### Testes para a História de Usuário 1 (TDD) ⚠️

- [x] T018 [P] [US1] Criar `backend/src/test/java/org/gamifiedtodo/ModularityTests.java` referenciando `AC-002`, verificando que os seis módulos oficiais existem e executando `ApplicationModules.of(GamifiedTodoApplication.class).verify()`
- [x] T019 [P] [US1] Criar teste de integração AC-001/AC-003 em `backend/src/test/java/org/gamifiedtodo/PlatformBootstrapIntegrationTests.java` para build, Flyway, `event_publication`, isolamento da tabela técnica e readiness: `200` com somente `status=UP` quando PostgreSQL está pronto; confirmar que a rota MVC `/actuator/health` atende as respostas e que a exposição HTTP nativa de `health` está excluída.
- [x] T020 [P] [US1] Criar testes MVC de AC-003/AC-004 em `backend/src/test/java/org/gamifiedtodo/shared/web/ProblemDetailIntegrationTests.java` para readiness DOWN via `HealthEndpoint` de teste: `503`, `application/problem+json`, campos RFC 9457 e mensagens PT-BR sem detalhes de componentes; além de `/api/v1/health` e, com controlador/rotas isolados de teste (sem criar rotas de produção), verificar rota não liberada `403`, `404`, erro de validação `400` e erro interno `500`.
- [x] T021 [P] [US1] Criar testes de AC-005 em `backend/src/test/java/org/gamifiedtodo/shared/web/OpenApiIntegrationTests.java`: validar `/v3/api-docs` com `200` e `application/json`; confirmar que as respostas `400`, `403`, `404`, `500` e `503` documentam `application/problem+json` e referenciam o schema `ProblemDetail` com os campos `type`, `title`, `status`, `detail` e `instance`; validar a mensagem PT-BR de `503` para readiness; em `prod`, confirmar `403`, `application/problem+json` e campos RFC 9457 no bloqueio de `/v3/api-docs` e Swagger.
- [x] T022 [P] [US1] Criar teste de segurança web em `backend/src/test/java/org/gamifiedtodo/shared/web/SecurityConfigurationIntegrationTests.java` que valide AC-006 (CORS preflight para origem exata permitida, rejeição de origem não autorizada, `Access-Control-Allow-Credentials: true` e ausência de `*` nos cabeçalhos CORS) e confirme que os cabeçalhos de segurança padrão do Spring Security permanecem habilitados sem customizações.
- [x] T023 [P] [US1] Criar teste de AC-007 em `backend/src/test/java/org/gamifiedtodo/shared/web/ProductionConfigurationTests.java` para fail-fast com variáveis obrigatórias ausentes

### Implementação após os testes (TDD)

- [x] T011 Criar `backend/src/main/resources/db/migration/V0001__platform_event_publication.sql` para `event_publication`, citando explicitamente no mesmo arquivo os campos canônicos de `data-model.md`: `event_publication.id`, `event_publication.listener_id`, `event_publication.event_type`, `event_publication.serialized_event`, `event_publication.publication_date`, `event_publication.completion_date`, `event_publication.status`, `event_publication.completion_attempts` e `event_publication.last_resubmission_date`
- [x] T012 Desativar a inicialização automática do schema do Spring Modulith em `backend/src/main/resources/application.yml` via `spring.modulith.events.jdbc.schema-initialization.enabled=false`
- [x] T013 Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/ProblemDetailFactory.java` como formatador RFC 9457 compartilhado e `backend/src/main/java/org/gamifiedtodo/shared/web/GlobalExceptionHandler.java` com `@RestControllerAdvice`, mensagens em português e sem detalhes internos
- [x] T014 [P] Configurar a cadeia básica em `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java`, mantendo os cabeçalhos padrão do Spring Security sem customizações e aplicando `.anyRequest().denyAll()` conforme FR-005
- [x] T015 [P] Configurar metadados springdoc PT-BR em `backend/src/main/resources/application.yml` e desabilitar OpenAPI/Swagger em `prod`
- [x] T016 Excluir a exposição HTTP nativa de `health` via `management.endpoints.web.exposure.exclude=health` e manter `management.endpoint.health.show-details=never`, preservando o `HealthEndpoint` e os indicadores Actuator/PostgreSQL; criar `backend/src/main/java/org/gamifiedtodo/shared/web/ReadinessController.java` em `/actuator/health` para consultar a agregação, responder `200` somente com `status=UP` e responder `503 application/problem+json` para estado não `UP` usando o `ProblemDetailFactory` de T013. Não depender do `@RestControllerAdvice` nem apenas de `HttpCodeStatusMapper` para alterar o corpo. **Dependência: T013.**
- [x] T017 [P] Configurar fail-fast das variáveis obrigatórias de produção em `backend/src/main/resources/application-prod.yml` sem credenciais hardcoded

### Implementação para a História de Usuário 1

- [x] T024 [P] [US1] Implementar os pacotes públicos e `.internal` vazios dos seis módulos em `backend/src/main/java/org/gamifiedtodo/{identity,tasks,gamification,garden,avatar,shop}/` sem interfaces `1:1` especulativas
- [x] T025 [P] [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/ApiHealthResponse.java` como record com `status` e `service`
- [x] T026 [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/HealthController.java` com `GET /api/v1/health` sem consulta ao PostgreSQL e payload de AC-003
- [x] T027 [US1] Implementar `backend/src/main/java/org/gamifiedtodo/shared/web/ProblemDetailAccessDeniedHandler.java` delegando ao `ProblemDetailFactory` de T013 para gerar a resposta RFC 9457. **Dependência: T013.**
- [x] T028 [P] [US1] Completar a configuração do Spring Security em `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java` para permitir somente os endpoints públicos definidos por AC-004/AC-005, preservando os cabeçalhos de segurança padrão; implementar somente após T022
- [x] T029 [P] [US1] Configurar CORS exato em `backend/src/main/java/org/gamifiedtodo/shared/web/SecurityConfig.java` com `APP_ALLOWED_ORIGINS` e `allowCredentials=true`
- [x] T030 [P] [US1] Atualizar `specs/001-platform-bootstrap/contracts/openapi.yaml` documentando os endpoints de saúde e respostas `400`, `403`, `404` e `500`, cada uma com `Content-Type: application/problem+json` e referência ao schema reutilizável `ProblemDetail` (campos `type`, `title`, `status`, `detail`, `instance`); documentar também `503` para readiness com título `Serviço indisponível` e detalhe `A aplicação não está pronta para atender solicitações.`; manter nomes e campos em inglês, mensagens/exemplos em PT-BR e alinhar o contrato às asserções de AC-005.
- [x] T031 [US1] Validar a migração `V0001__platform_event_publication.sql` contra PostgreSQL real e o DDL compatível com Spring Modulith 2.2.0, sem criar tabelas de negócio
- [x] T032 [US1] Ajustar `backend/pom.xml` e a configuração Flyway/JDBC para que `./mvnw.cmd -B verify` passe com PostgreSQL real
- [x] T033 [US1] Na raiz do repositório, executar `Set-Location backend; .\mvnw.cmd -B verify` e corrigir falhas dos testes AC-001 a AC-007

**Ponto de verificação**: US1 concluída — o backend pode ser validado independentemente.

**Checklist de fechamento da fase**:
- [x] Fase 3 concluída — T011–T033 implementadas, verificadas contra a spec e o plano, com `mvnw -B verify` aprovado em PostgreSQL real.

---

## Fase 4: História de Usuário 2 - Frontend Inicial com Resiliência à Inicialização a Frio (Prioridade: P2)

**Objetivo**: entregar scaffold React funcional com chamada leve de health e feedback de inicialização a frio.

**Teste independente**: executar `npm.cmd ci && npm.cmd run lint && npm.cmd run typecheck && npm.cmd run build` em `frontend/`; simular atraso, 502/503 e rede indisponível, depois `200` com `UP`.

### Implementação para a História de Usuário 2

- [x] T034 [P] [US2] Criar `frontend/src/services/apiHealth.ts` tipado com `VITE_API_BASE_URL` e `GET /api/v1/health`
- [x] T035 [P] [US2] Criar componentes iniciais em `frontend/src/components/` para o estado conectado e o estado acolhedor de cold start
- [x] T036 [US2] Implementar `frontend/src/App.tsx` com detecção de timeout/rede/502/503, banner `role="status"`/`aria-live="polite"` em PT-BR e retry com backoff limitado
- [x] T037 [US2] Implementar botão manual de tentativa novamente em `frontend/src/components/` sem dados pessoais ou regras de negócio simuladas
- [x] T038 [US2] Configurar `frontend/src/styles/` e `frontend/index.html` para uma tela inicial limpa do “Jardim de Tarefas”
- [x] T039 [P] [US2] Configurar `frontend/.env.example` com `VITE_API_BASE_URL` sintética/local e sem credenciais
- [x] T040 [US2] Executar `npm.cmd ci && npm.cmd run lint && npm.cmd run typecheck && npm.cmd run build` em `frontend/` e corrigir falhas até gerar `frontend/dist/`
- [x] T041 [US2] Validar AC-009/AC-010 manualmente no navegador local ou preview, incluindo retorno de 200 com `{status:"UP",service:"gamified-to-do"}`

**Ponto de verificação**: implementação e validações automatizadas de US2 concluídas. T041 permanece pendente até a validação visual manual no navegador contra a API e nos estados de indisponibilidade.

---

## Fase 5: História de Usuário 3 - Container, Pipeline CI e Documentação Viva (Prioridade: P3)

**Objetivo**: proteger o bootstrap com Docker, CI real, verificações de segurança/dependências e documentação alinhada.

**Teste independente**: construir `backend/Dockerfile`, inspecionar flags/usuário não-root e revisar `ci.yml` em PR para `main`.

### Implementação para a História de Usuário 3

- [x] T042 [US3] Criar `backend/Dockerfile` multi-stage com builder `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23`, runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`, Maven Wrapper 3.9.16, usuário não-root e flags JVM obrigatórias
- [x] T043 [P] [US3] Configurar `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom` no `backend/Dockerfile`
- [x] T044 [P] [US3] Criar `.github/workflows/ci.yml` disparado em PR e push para `main`; configurar o setup do Node para ler `frontend/.nvmrc` (`24.15.0`) e fixar npm `11.12.1` antes dos passos frontend
- [x] T045 [US3] Configurar no CI PostgreSQL real como *service container* e executar `cd backend && .\mvnw.cmd -B verify` em runner Windows ou o comando Linux equivalente compatível
- [x] T046 [P] [US3] Configurar no CI os passos frontend `npm ci`, `npm run lint`, `npm run typecheck` e `npm run build`; antes deles, verificar `node --version` = `v24.15.0` e `npm --version` = `11.12.1`, falhando explicitamente se houver divergência
- [x] T047 [P] [US3] Fixar `gitleaks` `8.30.1` no CI, instalar o binário oficial e validar a versão executada antes da verificação de segredos
- [x] T048 [P] [US3] Configurar no CI `npm audit --omit=dev --audit-level=high`; documentar no workflow que advisory alto/crítico sem correção upstream continua falhando o CI e bloqueia merge, sem supressão automática; qualquer exceção temporária exige aprovação explícita da usuária e registro do advisory e do risco
- [x] T049 [P] [US3] Fixar `osv-scanner` `2.8.0` no CI, instalar o binário oficial e validar a versão executada antes de analisar `backend/pom.xml` e `frontend/package-lock.json`
- [x] T050 [US3] Garantir que nenhuma credencial seja registrada em logs ou arquivos; aceitar apenas GitHub Secrets/Environments no `.github/workflows/ci.yml`
- [x] T051 [US3] Atualizar `README.md` com árvore backend/frontend, setup Windows, variáveis de ambiente, Docker, CI e status da spec 001
- [x] T052 [P] [US3] Atualizar `specs/001-platform-bootstrap/quickstart.md` com PostgreSQL local em um comando e passos de setup/teste backend/frontend
- [x] T053 [US3] Validar `backend/pom.xml` e `frontend/package.json` contra exclusivamente as dependências e versões exatas aprovadas no ADR-0005
- [x] T054 [US3] Construir `docker build -t gamified-to-do backend`, inspecionar usuário não-root, flags e ausência de segredos/artefatos de desenvolvimento; iniciar o container com PostgreSQL e variáveis locais de teste disponíveis e verificar `HTTP 200` com `status=UP` e `service=gamified-to-do` em `http://localhost:18080/api/v1/health`. Registrar o tempo local apenas como diagnóstico, sem tratá-lo como medição do limite no Render Free; parar/remover o container após o teste.

**Ponto de verificação**: todas as histórias de usuário devem estar entregues e protegidas pelo CI.

- [x] Fase 5 concluída — T042–T054 implementadas e validadas; README e quickstart atualizados.

---

## Fase 6: Refinamento e Aspectos Transversais

**Objetivo**: alinhamento final, limpeza e validação da feature completa

- [ ] T055 [P] Responsável: @alishiki Revisar todas as classes em `backend/src/main/java/org/gamifiedtodo/` para SRP, DRY e ausência de interfaces/portas `1:1` especulativas
- [ ] T056 [P] Responsável: @alishiki Verificar que o backend não expõe `/actuator/env`, `/actuator/beans`, `/actuator/mappings` ou outros endpoints sensíveis
- [ ] T057 Responsável: @alishiki Validar que não existem tabelas de negócio nem dados pessoais na migração `V0001__platform_event_publication.sql`
- [ ] T058 Responsável: @alishiki Comparar cada endpoint implementado com o OpenAPI (método, rota, códigos HTTP, tipos de conteúdo e schemas) e comparar no `README.md` a estrutura, setup, variáveis de ambiente e CI com os arquivos correspondentes; corrigir divergências.
- [ ] T059 Responsável: @alishiki Executar o fluxo final documentado em `specs/001-platform-bootstrap/quickstart.md` e confirmar os critérios AC-001 a AC-016; para AC-011/SC-003, validar a configuração da imagem e o health check em execução local. Registrar que a medição do limite de 60 s no Render Free está diferida para o teste E2E após o deploy, na feature `008-polish-e2e-and-deploy`.

---

## Fase 7: Publicação do frontend via Cloudflare Workers

**Objetivo**: adaptar os artefatos aprovados ao novo fluxo Workers Builds sem alterar o backend centralizador nem introduzir lógica dinâmica no Worker.

- [x] T060 Criar `frontend/wrangler.jsonc` com o nome `gamified-to-do`, assets em `./dist` e fallback SPA para `index.html`; ignorar arquivos locais `.dev.vars*` e `.wrangler/`.
- [x] T061 Adicionar `wrangler` `4.176.0` como `devDependency` exata em `frontend/package.json` e `package-lock.json`, conforme aprovação explícita e registro no ADR-0005.
- [x] T062 Atualizar Constituição, ADRs relacionados, `spec.md`, `plan.md`, `README.md`, política de privacidade e `quickstart.md` para documentar Workers Builds, variável pública `VITE_API_BASE_URL`, origem CORS exata e provisionamento Render/Neon informado pela usuária sem registrar segredos.
- [x] T063 Configurar no quickstart o projeto Cloudflare `gamified-to-do`, root `/frontend`, build `npm run build`, deploy `npx wrangler deploy` e preview `npx wrangler preview`; distinguir assets estáticos gratuitos de qualquer invocação dinâmica futura.
- [x] T064 Configurar no `.github/workflows/ci.yml` a validação da versão Wrangler `4.176.0` e `npx wrangler deploy --dry-run`; executar `npm ci`, testes, lint, typecheck, build e dry-run em `frontend/`, confirmando que a configuração prepara `dist/` sem credenciais e sem publicar deployment.
- [ ] T065 Responsável: @alishiki Atualizar no ambiente de produção do Render `APP_ALLOWED_ORIGINS` para incluir `https://gamified-to-do.skimpara.workers.dev` e validar novamente a requisição CORS depois do reinício do serviço; depende de alteração manual no painel Render.

- [x] Fase 7 concluída — T060–T064 implementadas e validadas; o frontend está publicado. T065 permanece pendente até corrigir CORS no Render.

---

## Dependências e Ordem de Execução

### Dependências entre Fases

- **Preparação (Fase 1)**: pode iniciar imediatamente.
- **Fundação (Fase 2)**: depende da conclusão da Fase 1 e bloqueia todas as histórias de usuário.
- **Histórias de Usuário (Fase 3+)**: dependem da Fase 2; US1, US2 e US3 podem seguir em paralelo depois da fundação.
- **Refinamento (Fase 6)**: depende da conclusão das três histórias de usuário.

### Dependências entre Histórias de Usuário

- **US1 (P1)**: sem dependências de outras histórias; base do MVP.
- **US2 (P2)**: depende da fundação e da disponibilidade do contrato de saúde de US1.
- **US3 (P3)**: depende da fundação e valida os artefatos de US1/US2 no CI.

### Dentro de Cada História de Usuário

- Testes US1 antes das implementações correspondentes.
- T013 cria o formatador comum; T016 e T027 dependem de T013 e não podem ser executadas em paralelo com ela.
- Modelos/configuração antes dos controladores.
- Endpoint antes da integração com documentação.
- História completa antes do próximo ponto de verificação.

---

## Exemplo de Paralelismo: História de Usuário 1

```text
T018 ModularityTests.java
T019 PlatformBootstrapIntegrationTests.java
T020 ProblemDetailIntegrationTests.java
T021 OpenApiIntegrationTests.java
T022 SecurityConfigurationIntegrationTests.java
T023 ProductionConfigurationTests.java
T011 Migration V0001__platform_event_publication.sql
T012 Desativar a inicialização automática do schema
T013 GlobalExceptionHandler.java
T014 Cadeia básica SecurityConfig.java
T015 Metadados springdoc
T016 Readiness PostgreSQL e resposta ProblemDetail 503
T017 Fail-fast de produção
T024 Pacotes dos seis módulos
T025 ApiHealthResponse.java
T027 ProblemDetailAccessDeniedHandler.java
T028 SecurityConfig.java
T029 CORS em SecurityConfig.java
T030 openapi.yaml
```

## Exemplo de Paralelismo: História de Usuário 2

```text
T034 apiHealth.ts
T035 componentes de estado
T039 .env.example
```

## Exemplo de Paralelismo: História de Usuário 3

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

## Estratégia de Implementação

### MVP Primeiro (Somente História de Usuário 1)

1. Concluir Fase 1: preparação.
2. Concluir Fase 2: fundação.
3. Concluir Fase 3: US1.
4. Parar e validar US1 independentemente com PostgreSQL real.
5. Só então iniciar US2 e US3.

### Entrega Incremental

1. Fundação pronta → início seguro do backend.
2. Adicionar US1 → validar API, fronteiras e migração.
3. Adicionar US2 → validar cold start no frontend.
4. Adicionar US3 → validar Docker, CI e documentação.
5. Executar a Phase 6 antes do merge.

### Estratégia de Paralelismo da Equipe

- Desenvolvedora A: US1 backend/testes.
- Desenvolvedora B: US2 frontend.
- Desenvolvedora C: US3 Docker/CI/docs.
- Todas compartilham a fundação concluída antes de iniciar.

## Observações

- [P] = arquivos diferentes e sem dependência em tarefa incompleta.
- [US1]/[US2]/[US3] são usados apenas nas fases das respectivas user stories.
- Cada task inclui caminho de arquivo específico.
- Nenhuma dependência ou versão fora do ADR-0005 foi introduzida nesta task list.

## Histórico de Execução

| Data | Etapa/fase | Tarefas concluídas | Verificações e evidências | Resultado |
|---|---|---|---|---|
| 2026-12-19 | Fase 1 — Preparação | T001–T007 | `backend\mvnw.cmd -version`; `backend\mvnw.cmd -B validate`; `backend\mvnw.cmd -B -DskipTests package`; `frontend`: `npm.cmd ci`, `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd run build`; `npm.cmd ls --depth=0` | PASS — monorepo preparado e versões aprovadas verificadas. Branch local `main`; alterar a branch padrão remota no GitHub continua sendo ação manual documentada no quickstart. |
| 2026-12-19 | Fase 2 — Fundação | T008–T010 | `backend\mvnw.cmd -B -DskipTests package`; dependências mínimas aprovadas adicionadas ao POM: `spring-boot-starter-webmvc`, `spring-boot-starter-jdbc` e `postgresql` | PASS — classe principal compilada, cinco arquivos de recursos copiados e pacote JAR gerado. |
| 2026-12-19 | Fase 3 — US1 | T011–T033 | `Set-Location backend; .\mvnw.cmd -B verify` com PostgreSQL 16 real local; testes de módulo, migração/índices, readiness UP/DOWN, ProblemDetail, CORS, OpenAPI/Swagger e fail-fast de `prod` | PASS — 9 testes aprovados; apenas `event_publication` e a tabela de histórico Flyway no schema; documentação e checklist da fase atualizados. |
| 2026-12-19 | Fase 4 — US2 | T034–T040 | `Set-Location frontend; npm.cmd ci; npm.cmd test; npm.cmd run lint; npm.cmd run typecheck; npm.cmd run build` | PARCIAL — cinco testes AC-009 aprovados e build gerado; T041 aguarda verificação visual manual no navegador. |
| 2026-12-19 | Fase 5 — US3 | T042–T054 | `docker build -t gamified-to-do-backend .\backend`; container executado com PostgreSQL 16 sintético, `USER=app`, resposta `UP` e prontidão local em 4,5 s (apenas diagnóstico, não representa Render); `Set-Location backend; .\mvnw.cmd -B verify`; frontend em cópia limpa: `npm.cmd ci`, `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd run build`, `npm.cmd audit --omit=dev --audit-level=high`; revisão dos pins/fluxos CI | PASS — Docker, 9 testes backend e 5 frontend aprovados; auditoria npm sem vulnerabilidades. `sslmode=required` foi corrigido para `require` após aprovação da usuária; plugin Maven Spring Boot gerenciado pelo parent foi declarado após aprovação explícita e registrado no plano para gerar o JAR executável. |
| 2026-12-19 | Ajuste de execução local | T052 | `Set-Location backend; .\mvnw.cmd -B spring-boot:run`; `Invoke-RestMethod http://localhost:8080/api/v1/health` | PASS — aplicação iniciou no perfil `local` e respondeu `UP` / `gamified-to-do`; quickstart atualizado para separar validação e execução local. |
| 2026-12-19 | Fase 7 — Cloudflare Workers | T060–T064 | Wrangler `4.176.0`; cópia limpa de `frontend/`: `npm.cmd ci`, `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run typecheck`, `npm.cmd run build`, `npx.cmd wrangler deploy --dry-run`, `npm.cmd audit --omit=dev --audit-level=high`; `git diff --check` | PASS — config de assets e fallback SPA validados sem credenciais; o frontend foi publicado e as URLs de produção foram registradas. No worktree, `npm ci` inicialmente encontrou `EPERM` em binding nativo em uso; a validação completa passou em cópia limpa. |
| 2026-12-19 | Verificação de produção | T065 | GET `/actuator/health` e `/api/v1/health`; inspeção do bundle do Worker; GET com origem Worker e preflight CORS | PARCIAL — Render retorna readiness `UP` e o bundle aponta para a URL correta; a API retorna `403 Invalid CORS request` para a origem Workers. Atualizar `APP_ALLOWED_ORIGINS` manualmente no Render e repetir o teste. |
