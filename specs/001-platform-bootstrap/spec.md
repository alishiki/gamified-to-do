# Feature Specification: Platform Bootstrap (`001-platform-bootstrap`)

**Feature Branch**: `001-platform-bootstrap` (baseada na branch padrão `main`)

**Created**: 2026-12-18

**Status**: Approved (pronta para `/speckit-plan` → `/speckit-tasks` → `/speckit-implement` no IntelliJ + Copilot)

**Input**: Reorganizar o repositório `gamified-to-do` em monorepo `backend/` + `frontend/` com branch padrão `main`, inicializar o monólito modular Spring Boot `4.2.0` / Spring Modulith `2.2.0` (6 módulos, `NamedParameterJdbcTemplate`, Flyway, `ProblemDetail`, Swagger/OpenAPI PT-BR, Docker Zulu 25 ajustado para 512 MB), criar o scaffold React + TypeScript + Vite com tratamento amigável de *cold start* e configurar o pipeline `ci.yml` com PostgreSQL real.

**ADRs normativos**: [ADR-0001](../../docs/adr/0001-arquitetura-monolito-modular-e-repositorio.md) · [ADR-0002](../../docs/adr/0002-persistencia-flyway-e-ledger-atomico.md) · [ADR-0005](../../docs/adr/0005-stack-dependencias-e-free-tier.md)

---

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Estrutura Modular do Backend com Verificação de Fronteiras e Saúde da API (Priority: P1)

Como desenvolvedora do `gamified-to-do`, quero ter o backend organizado em `backend/` sob o pacote `org.gamifiedtodo` com os 6 módulos oficiais (`identity`, `tasks`, `gamification`, `garden`, `avatar`, `shop`), conexão PostgreSQL via Flyway e endpoint de saúde padronizado, para garantir fronteiras rígidas e uma base pronta para as próximas specs.

**Why this priority**: bloqueia todas as demais specs (`002`–`008`); corrige o typo inicial (`org.gamefiedtodo`), adiciona o Maven Wrapper `3.9.16` e trava o DAG modular desde o primeiro commit de código.

**Independent Test**: executar `./mvnw -B verify` (com PostgreSQL real disponível) e verificar que a aplicação sobe, aplica migrações Flyway sem erro, aprova `ModularityTests`, responde `200 OK` em `/api/v1/health` e `/actuator/health`, devolve `ProblemDetail` (RFC 9457) em erro/404 e expõe `/v3/api-docs` e `/swagger-ui.html` em PT-BR.

**Acceptance Scenarios (`AC-*`)**:

1. **AC-001** — **Given** o repositório reorganizado em `backend/` e `frontend/` (e o antigo `org.gamefiedtodo.Main` removido/substituído), **When** `./mvnw -B verify` é executado dentro de `backend/`, **Then** o Maven Wrapper usa Apache Maven `3.9.16`, compila em Java `25` e conclui com sucesso.
2. **AC-002** — **Given** os 6 módulos criados em `org.gamifiedtodo.{identity,tasks,gamification,garden,avatar,shop}`, **When** o teste `ModularityTests` executa `ApplicationModules.of(GamifiedTodoApplication.class).verify()`, **Then** nenhuma violação de fronteira ou dependência cíclica é encontrada.
3. **AC-003** — **Given** um banco PostgreSQL real vazio, **When** o backend inicializa, **Then** o Flyway executa a migração base (ex.: tabela de controle/extensões ou `event_publication` do Spring Modulith JDBC, sem tabelas de negócio fora desta spec) e `GET /api/v1/health` e `GET /actuator/health` retornam `200 OK` com status `"UP"` sem vazar credenciais ou versão interna sensível.
4. **AC-004** — **Given** uma requisição para rota inexistente ou erro simulado em teste, **When** a API responde, **Then** o mapeamento ocorre via **`@RestControllerAdvice` global** em `org.gamifiedtodo.shared.web`, devolvendo `ProblemDetail` (RFC 9457) com `Content-Type: application/problem+json`, mensagem em português (BR) e **zero** *stack trace*, detalhe SQL ou `try/catch` duplicado em controllers.
5. **AC-005** — **Given** o backend em execução, **When** `GET /v3/api-docs` é consultado, **Then** o contrato OpenAPI 3 válido é retornado contendo título/descrição em PT-BR, nomes/campos em inglês, rota `/api/v1/health` documentada e apenas exemplos sintéticos (se houver).
6. **AC-006** — **Given** uma origem permitida em `APP_ALLOWED_ORIGINS` e uma origem não autorizada, **When** requisições CORS *preflight* (`OPTIONS`) são enviadas, **Then** apenas a origem exata configurada é aceita (`Access-Control-Allow-Credentials: true`) e nunca `*`.
7. **AC-007** — **Given** as variáveis de ambiente obrigatórias ausentes em perfil de produção (`prod`), **When** o contexto Spring tenta inicializar, **Then** a inicialização falha rapidamente (*fail-fast*) sem recorrer a credenciais *hardcoded*.

---

### User Story 2 - Frontend Inicial com Resiliência a *Cold Start* (Priority: P2)

Como usuária acessando o Jardim de Tarefas após período de inatividade do Render Free (~1 min), quero visualizar imediatamente uma interface acolhedora que verifica o estado da API e informa gentilmente que o jardim está acordando, sem telas de erro técnico cruas.

**Why this priority**: valida o pipeline React + TypeScript + Vite para o Cloudflare Pages e já entrega a exigência de *cold start* amigável da Constituição (Princípio IV).

**Independent Test**: rodar `npm ci && npm run lint && npm run typecheck && npm run build` em `frontend/`; em execução local ou preview, simular resposta lenta/erro de rede e confirmar que o banner acolhedor aparece com *retry* automático até receber `200 OK` de `/api/v1/health`.

**Acceptance Scenarios (`AC-*`)**:

1. **AC-008** — **Given** o projeto em `frontend/` usando React + TypeScript + Vite com `package-lock.json` e apenas dependências aprovadas no `ADR-0005`, **When** `npm ci && npm run lint && npm run typecheck && npm run build` é executado, **Then** todas as etapas passam sem erros e geram `frontend/dist/`.
2. **AC-009** — **Given** o frontend carregando e a primeira chamada para `${VITE_API_BASE_URL}/api/v1/health` demorando ou retornando erro de rede/502/503, **When** o componente inicial detecta indisponibilidade temporária, **Then** exibe mensagem acolhedora em PT-BR (ex.: *"Acordando seu jardim... isso pode levar até 1 minuto."*), estado acessível (`role="status"` / `aria-live="polite"`) e executa novas tentativas com *backoff* limitado até estabilizar ou oferecer botão manual de tentar novamente.
3. **AC-010** — **Given** a API respondendo `200 OK`, **When** o frontend recebe o status `"UP"`, **Then** exibe tela inicial limpa do "Jardim de Tarefas" informando serviço conectado (sem exibir dados pessoais nem regras de negócio simuladas no cliente).

---

### User Story 3 - Container Render Free (512 MB), Pipeline CI e Documentação Viva (Priority: P3)

Como mantenedora do projeto, quero um `Dockerfile` otimizado para Java 25 (Zulu) em 512 MB RAM, o workflow `.github/workflows/ci.yml` validando backend (com PostgreSQL real), frontend, segredos e dependências em PRs para `main`, e `README.md` atualizado com os novos comandos reais.

**Why this priority**: fecha o DoD da Constituição (Princípios IV, VIII, X e XI) para que todas as próximas specs já nasçam protegidas pelo CI.

**Independent Test**: construir a imagem Docker em `backend/`, inspecionar flags JVM e usuário não-root, e verificar o arquivo `.github/workflows/ci.yml` (rodando em PR para `main`).

**Acceptance Scenarios (`AC-*`)**:

1. **AC-011** — **Given** `backend/Dockerfile` multi-stage, **When** a imagem é construída com `docker build backend`, **Then** o runtime utiliza **Java 25 (Zulu)**, executa com usuário **não-root**, define as flags `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` e não contém segredos nem artefatos de dev.
2. **AC-012** — **Given** `.github/workflows/ci.yml`, **When** um Pull Request é aberto contra `main` (ou push em `main`), **Then** o pipeline executa: (a) backend `./mvnw -B verify` com PostgreSQL real via *service container*, (b) frontend `npm ci && npm run lint && npm run typecheck && npm run build`, (c) verificação de segredos (ex.: `gitleaks` ou equivalente sem licença paga) e verificação de dependências (`npm audit --omit=dev --audit-level=high` e checagem equivalente Maven se aprovada).
3. **AC-013** — **Given** a conclusão da spec `001`, **When** alguém consulta o `README.md`, **Then** a árvore do repositório, os comandos de setup local (`backend/` e `frontend/`), as notas de Windows (`npm.cmd`, `.\mvnw.cmd`), as variáveis de ambiente e o status da spec `001` refletem fielmente a implementação (zero divergência).
4. **AC-014** — **Given** a verificação de `pom.xml` e `package.json`, **When** revisadas as dependências adicionadas, **Then** todas constam exatamente no `ADR-0005` com versões explícitas travadas e nenhuma biblioteca não aprovada foi introduzida.
5. **AC-015** — **Given** revisão estrutural do código gerado no bootstrap, **When** analisados os módulos e utilitários em `org.gamifiedtodo`, **Then** classes e métodos são pequenos e coesos (SRP/DRY), seguem a convenção de pacotes do `ADR-0001` e **não** existem interfaces/portas especulativas `1:1` sem integração externa ou variação real prevista (Princípio XII).

---

### Edge Cases

- **Backend sem banco no startup de teste local:** testes de integração exigem PostgreSQL real; documentar em `quickstart.md` como subir um container PostgreSQL local em 1 comando (sem *fallback* silencioso para H2 em testes de integração).
- **Neon *scale-to-zero* (latência inicial):** HikariCP deve respeitar `maximum-pool-size: 4` (faixa 3–5) e `connection-timeout: 15000` (15 s), evitando falhas imediatas no primeiro acesso.
- **Endpoints Actuator expostos:** apenas `/actuator/health` deve ficar público; `/actuator/env`, `/actuator/beans`, `/actuator/mappings`, etc., permanecem desabilitados.
- **Renomeação `master` → `main`:** garantir que `ci.yml` aponte para `main`; se a renomeação no GitHub depender de ação manual da usuária, registrar o passo exato no `quickstart.md` / checklist de PR (sem reescrever histórico com *force push* inesperado).

---

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: O repositório MUST separar código em `backend/` (Java 25 / Maven `3.9.16` / Spring Boot `4.2.0` / Spring Modulith `2.2.0`) e `frontend/` (React + TypeScript + Vite), removendo o antigo pacote `org.gamefiedtodo` e padronizando o pacote base em `org.gamifiedtodo`.
- **FR-002**: O backend MUST declarar exatamente os 6 módulos (`identity`, `tasks`, `gamification`, `garden`, `avatar`, `shop`) com validação automatizada de fronteiras via `ModularityTests`.
- **FR-003**: O backend MUST expor `GET /api/v1/health` (JSON enxuto `{ "status": "UP", "service": "gamified-to-do" }`) e `GET /actuator/health`, ambos públicos e sem dados sensíveis.
- **FR-004**: O backend MUST configurar `@RestControllerAdvice` global (em `org.gamifiedtodo.shared.web`) devolvendo `ProblemDetail` (RFC 9457) para erros HTTP/validação com mensagens em PT-BR e sem *stack trace*, evitando tratamento duplicado nos controladores (Princípio XII).
- **FR-005**: O backend MUST configurar CORS restrito às origens exatas em `APP_ALLOWED_ORIGINS` (com `allowCredentials = true`) e cabeçalhos básicos de segurança via Spring Security `7.2.0` (negando rotas não mapeadas/não liberadas explicitamente por padrão — *default deny*).
- **FR-006**: O backend MUST configurar `springdoc-openapi-starter-webmvc-ui:3.1.1` com metadados PT-BR e schema OpenAPI 3 válido em `/v3/api-docs`.
- **FR-007**: O frontend MUST consumir `VITE_API_BASE_URL` para checar `/api/v1/health`, exibir feedback amigável de *cold start* com *retry* limitado/backoff e passar em `lint`, `typecheck` e `build`.
- **FR-008**: O repositório MUST conter `backend/Dockerfile` (Zulu 25, não-root, JVM 512 MB), `.github/workflows/ci.yml` (branch `main`, PostgreSQL *service container*, segredos/dependências) e `README.md` atualizado.
- **FR-009**: Nenhuma tabela de negócio (usuárias, tarefas, carteiras, jardins, avatares ou lojas), nenhuma moeda, nenhum endpoint de domínio e nenhuma dependência fora do `ADR-0005` MUST ser criada nesta spec.

### Key Entities *(include if feature involves data)*

- Nesta spec **não** há entidades de negócio. Apenas a infraestrutura base de migração **Flyway** e, quando configurado `spring-modulith-starter-jdbc`, a tabela técnica `event_publication` (sem dados pessoais).

---

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: `./mvnw -B verify` em `backend/` passa 100% em ambiente limpo com PostgreSQL real, incluindo `ModularityTests`, testes de `/api/v1/health`, `ProblemDetail`, CORS e contrato `/v3/api-docs`.
- **SC-002**: `npm ci && npm run lint && npm run typecheck && npm run build` em `frontend/` passa 100% com zero erros de TypeScript ou lint.
- **SC-003**: Imagem Docker construída em `backend/` roda com usuário não-root, JVM ajustada para 512 MB (`-XX:MaxRAMPercentage=70 -XX:+UseSerialGC`) e inicia dentro da restrição do Render Free.
- **SC-004**: Pipeline `ci.yml` verde em PR para `main`, incluindo verificação de segredos e dependências.
- **SC-005**: `README.md` e OpenAPI (`/v3/api-docs`) 100% alinhados à implementação entregue.

---

## Assumptions

- Todas as dependências iniciais de `backend/pom.xml` e `frontend/package.json` seguem o [ADR-0005](../../docs/adr/0005-stack-dependencias-e-free-tier.md) já aprovado.
- **Nota sobre starters Boot 4.2:** caso algum starter modularizado do Boot `4.2.0` (ex.: `spring-boot-starter-restclient` ou `spring-boot-starter-jdbc`) apresente nome distinto no Maven Central durante o `/speckit-plan` ou build, o Copilot deve confirmar o artefato oficial equivalente **do mesmo Boot `4.2.0`** e registrar em `plan.md` antes de prosseguir (Princípio XI).
- A integração com **Resend Free**, JWT, cookies e endpoints LGPD será especificada e implementada na **`specs/002-identity-auth-lgpd`** — não nesta spec `001`.
- Os comandos de *lint* / *typecheck* em `frontend/package.json` usarão `eslint` e `tsc --noEmit` (zero dependência extra não aprovada).
- A configuração dos serviços em nuvem (Cloudflare Pages, Render Free, Neon Free) é preparada aqui via `Dockerfile`/`README`, mas o deploy e validação E2E final em produção são concluídos em `008-polish-e2e-and-deploy` (ou progressivamente conforme a usuária desejar).
