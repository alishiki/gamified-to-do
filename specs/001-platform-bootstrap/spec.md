# Especificação da Funcionalidade: Platform Bootstrap (`001-platform-bootstrap`)

**Branch da Feature**: `001-platform-bootstrap` (baseada na branch padrão `main`)

**Criada**: 2026-12-18

**Status**: Esclarecida e aprovada; configuração Cloudflare Workers implementada e frontend publicado. A validação de origem CORS em produção (T065), validação visual manual (T041) e refinamento da Fase 6 permanecem pendentes.

**Entrada**: Reorganizar o repositório `gamified-to-do` em monorepo `backend/` + `frontend/` com branch padrão `main`, inicializar o monólito modular Spring Boot `4.2.0` / Spring Modulith `2.2.0` (6 módulos, `NamedParameterJdbcTemplate`, Flyway, `ProblemDetail`, Swagger/OpenAPI PT-BR, Docker Zulu 25 ajustado para 512 MB), criar o scaffold React + TypeScript + Vite com tratamento amigável de *cold start*, publicar assets estáticos em Cloudflare Workers via Wrangler e configurar o pipeline `ci.yml` com PostgreSQL real.

**ADRs normativos**: [ADR-0001](../../docs/adr/0001-arquitetura-monolito-modular-e-repositorio.md) · [ADR-0002](../../docs/adr/0002-persistencia-flyway-e-ledger-atomico.md) · [ADR-0005](../../docs/adr/0005-stack-dependencias-e-free-tier.md)

---

## Esclarecimentos

### Sessão 2026-12-18

- Q: Como as versões das dependências frontend devem ser aprovadas e travadas nesta feature? → A: A usuária aprovou em 2026-12-18 as versões estáveis exatas registradas no ADR-0005: `react`/`react-dom` 19.3.1, `@types/react` 19.3.4, `@types/react-dom` 19.3.0, `vite` 8.4.4, `@vitejs/plugin-react` 6.3.1, `typescript` 6.0.3, `eslint` 10.17.0, `@eslint/js` 10.0.1, `typescript-eslint` 8.76.0, `eslint-plugin-react-hooks` 7.1.1, `eslint-plugin-react-refresh` 0.5.8 e `globals` 17.15.0. Fixar sem `^`/`~` em `package.json` e `package-lock.json` antes da implementação; nenhuma versão será aprovada apenas por faixa ou nome de pacote.
- Q: Em quantos segundos o container deve ficar pronto em cold start no limite Render Free? → A: Até 60 segundos, medidos do início do processo até a primeira resposta `200 OK` em `/api/v1/health`.
- Q: Qual deve ser o limite de tentativas e o comportamento final do retry do frontend no cold start? → A: Executar 3 tentativas no total, com esperas de 2 e 4 segundos entre elas; ao esgotar as tentativas, manter o botão manual de tentar novamente.
- Q: Quais respostas de erro devem ser documentadas no OpenAPI desta feature? → A: Documentar `400` para validação, `403` para segurança, `404` para rota inexistente e `500` para erro interno, todos com schema `ProblemDetail` e `Content-Type: application/problem+json`, sem detalhes internos.
- Q: Quais asserções CORS devem existir no teste de preflight? → A: Validar a origem exata permitida, rejeitar uma origem não autorizada, exigir `Access-Control-Allow-Credentials: true` e garantir que o cabeçalho não use `*`.
- Q: Qual resposta deve documentar o estado de prontidão indisponível em `GET /actuator/health`? → A: Quando o PostgreSQL não estiver pronto, retornar `503 (Serviço indisponível)` como `application/problem+json`, sem detalhes dos componentes, com `title: "Serviço indisponível"` e `detail: "A aplicação não está pronta para atender solicitações."`. Para cumprir esse contrato, excluir apenas a exposição HTTP nativa do endpoint de saúde (`management.endpoints.web.exposure.exclude=health`) e atender a mesma rota por um controller MVC que consulta `HealthEndpoint`; não depender de `@RestControllerAdvice` nem de `HttpCodeStatusMapper`, pois o Actuator produz uma resposta normal de endpoint e o mapper trata o código HTTP, não o corpo ProblemDetail.
- Q: Como tratar advisory alto/crítico do `npm audit` sem correção upstream? → A: Falhar o CI e bloquear o merge; não ignorar nem suprimir automaticamente o advisory. Uma exceção temporária exige aprovação explícita da usuária e registro do advisory e do risco.
- Q: Qual código HTTP e comportamento a API deve devolver para rota não liberada ou inexistente na spec `001` sob *default deny*? → A: Opção A — `.anyRequest().denyAll()` com `AccessDeniedHandler` emitindo `403 (Acesso negado)` em `application/problem+json` (PT-BR, sem *stack trace*) para qualquer rota não liberada (inclusive inexistentes); `AC-004` valida `403` via camada de segurança e `404` via erro MVC/rota de teste isolada. Na spec `002`, migra-se para `.anyRequest().authenticated()`.
- Q: Quem deve criar e gerenciar a tabela técnica `event_publication` do Spring Modulith JDBC na migração inicial? → A: Opção A — criar explicitamente via migração Flyway `V0001__platform_event_publication.sql` (conferindo na implementação o DDL exato esperado pelo `spring-modulith-starter-jdbc` `2.2.0`) e desativar `spring.modulith.events.jdbc.schema-initialization.enabled=false`.
- Q: `GET /api/v1/health` deve verificar a conexão com o PostgreSQL ou apenas a disponibilidade da API? → A: Opção A — `GET /api/v1/health` verifica apenas *liveness* da API (sem consultar o PostgreSQL, poupando CU-hours do Neon Free em visitas à tela inicial); `GET /actuator/health` valida também a prontidão do PostgreSQL com `show-details: never`.
- Q: Os endpoints OpenAPI (`/v3/api-docs` e `/swagger-ui.html`) devem ficar públicos também em `prod`? → A: Opção A — habilitar e liberar `/v3/api-docs/**`, `/swagger-ui.html` e `/swagger-ui/**` apenas fora de `prod` (`local`/`dev`/`test` e CI); em `prod`, manter `springdoc.api-docs.enabled=false` e `springdoc.swagger-ui.enabled=false` por padrão e fora da allowlist do Spring Security.
- Q: Quais verificações gratuitas de segredos e dependências devem ficar fixadas no `.github/workflows/ci.yml` sem adicionar plugins ao `pom.xml`/`package.json`? → A: Aprovação explícita, conforme Princípio XI, de `gitleaks` `8.30.1` (MIT) para segredos, `npm audit --omit=dev --audit-level=high` com npm `11.12.1` e `osv-scanner` `2.8.0` (Apache-2.0) para Maven e npm. As versões correspondem às releases oficiais verificadas em 2026-12-18 e devem ser fixadas e verificadas no runner. A escolha evita revisão manual não repetível e cobertura restrita a npm; os scanners são gratuitos, executam somente no CI, consomem minutos de runner, não alteram o free-tier de produção e não adicionam plugins ou dependências aos manifests Maven/npm. O OSV consulta advisories públicos usando identificadores/versões dos manifests; não recebe credenciais ou dados pessoais. Credenciais permanecem exclusivamente em GitHub Secrets/Environments.

### Sessão 2026-12-19

- Q: Como configurar a hospedagem do frontend no novo fluxo Cloudflare Workers Builds? → A: A usuária aprovou substituir Cloudflare Pages por Cloudflare Workers Static Assets. Configurar o projeto `gamified-to-do`, diretório `/frontend`, build `npm run build`, deploy `npx wrangler deploy` e preview `npx wrangler preview`; publicar `./dist` com fallback SPA. A usuária aprovou `wrangler` `4.176.0` como `devDependency` exata, registrada no ADR-0005. `VITE_API_BASE_URL` é variável pública de build; o token de deploy fica somente no Cloudflare.
- Q: Qual é o estado do provisionamento externo informado pela usuária? → A: Em 2026-12-19, a usuária informou que o backend já foi publicado no Render, as tabelas do banco foram criadas no Neon e algumas variáveis de ambiente foram configuradas. Não registrar valores ou credenciais que não foram fornecidos.

---

## Cenários de Uso e Testes *(obrigatório)*

### História de Usuário 1 - Estrutura Modular do Backend com Verificação de Fronteiras e Saúde da API (Prioridade: P1)

Como desenvolvedora do `gamified-to-do`, quero ter o backend organizado em `backend/` sob o pacote `org.gamifiedtodo` com os 6 módulos oficiais (`identity`, `tasks`, `gamification`, `garden`, `avatar`, `shop`), conexão PostgreSQL via Flyway e endpoint de saúde padronizado, para garantir fronteiras rígidas e uma base pronta para as próximas specs.

**Por que esta prioridade**: bloqueia todas as demais specs (`002`–`008`); corrige o typo inicial (`org.gamefiedtodo`), adiciona o Maven Wrapper `3.9.16` e trava o DAG modular desde o primeiro commit de código.

**Teste independente**: executar `./mvnw -B verify` (com PostgreSQL real disponível) e verificar que a aplicação sobe, aplica migrações Flyway sem erro, aprova `ModularityTests`, responde `200 OK` em `/api/v1/health` e `/actuator/health` quando pronta, responde `503 ProblemDetail` em PT-BR quando a readiness está indisponível, devolve `ProblemDetail` (RFC 9457) em `403` (rota não liberada sob *default deny*) e em erros MVC/`404` de teste, e expõe `/v3/api-docs` e `/swagger-ui.html` em PT-BR.

**Cenários de Aceite (`AC-*`)**:

1. **AC-001** — **Dado** o repositório reorganizado em `backend/` e `frontend/` (com `<groupId>org.gamifiedtodo</groupId>` em `backend/pom.xml`, substituindo `org.multikoisas`, e o antigo `org.gamefiedtodo.Main` removido/substituído), **Quando** `./mvnw -B verify` é executado dentro de `backend/`, **Então** o Maven Wrapper usa Apache Maven `3.9.16`, compila em Java `25` e conclui com sucesso.
2. **AC-002** — **Dado** os 6 módulos criados em `org.gamifiedtodo.{identity,tasks,gamification,garden,avatar,shop}`, **Quando** o teste `ModularityTests` executa `ApplicationModules.of(GamifiedTodoApplication.class).verify()`, **Então** nenhuma violação de fronteira ou dependência cíclica é encontrada.
3. **AC-003** — **Dado** um banco PostgreSQL real vazio, **Quando** o backend inicializa, **Então** o Flyway executa a migração `V0001__platform_event_publication.sql` (criando a tabela técnica `event_publication` conforme o DDL exato esperado pelo `spring-modulith-starter-jdbc` `2.2.0`, com `spring.modulith.events.jdbc.schema-initialization.enabled=false` e sem tabelas de negócio fora desta spec), `GET /api/v1/health` retorna `200 OK` com `{ "status": "UP", "service": "gamified-to-do" }` sem consultar o banco (*liveness* leve) e `GET /actuator/health`, atendido por adaptador MVC sobre a agregação `HealthEndpoint` do Actuator, valida a conexão PostgreSQL e retorna `200 OK` somente com `"status": "UP"` quando pronto. A exposição HTTP nativa do endpoint `health` do Actuator fica excluída para evitar conflito de rota; `management.endpoint.health.show-details` permanece como `never` e detalhes dos componentes, credenciais e versões internas não são expostos. Se o banco não estiver pronto, o adaptador retorna `503` em `application/problem+json`, com título `Serviço indisponível` e detalhe `A aplicação não está pronta para atender solicitações.`
4. **AC-004** — **Dado** (a) uma requisição para rota não liberada (inclusive inexistente) sob `.anyRequest().denyAll()` ou (b) um erro HTTP/`404` simulado em teste MVC isolado, **Quando** a API responde, **Então** (a) o `AccessDeniedHandler` devolve `403` (Acesso negado) e (b) o **`@RestControllerAdvice` global** em `org.gamifiedtodo.shared.web` devolve o status adequado (`404`/erro de validação) — ambos em `ProblemDetail` (RFC 9457) com `Content-Type: application/problem+json`, mensagem em português (BR) e **zero** *stack trace*, detalhe SQL ou `try/catch` duplicado em controladores.
5. **AC-005** — **Dado** o backend em execução, **Quando** `GET /v3/api-docs` é consultado fora de `prod` (`local`/`dev`/`test`), **Então** o contrato OpenAPI 3 válido é retornado contendo título/descrição em PT-BR, nomes/campos em inglês, endpoints de saúde documentados, um schema `ProblemDetail` reutilizável e respostas `400`, `403`, `404` e `500` com `application/problem+json`; `/actuator/health` também documenta a resposta `503` como `application/problem+json`, com título `Serviço indisponível` e detalhe `A aplicação não está pronta para atender solicitações.`. Não expor detalhes internos nem exemplos não sintéticos; no perfil `prod`, `/v3/api-docs` e `/swagger-ui.html` permanecem desabilitados por padrão (`403`, acesso negado, em `ProblemDetail`).
6. **AC-006** — **Dado** uma origem permitida em `APP_ALLOWED_ORIGINS` e uma origem não autorizada, **Quando** requisições CORS *preflight* (`OPTIONS`) são enviadas, **Então** o teste aceita apenas a origem exata configurada, rejeita a origem não autorizada, exige `Access-Control-Allow-Credentials: true` e verifica a ausência de `*` em todos os cabeçalhos CORS aplicáveis.
7. **AC-007** — **Dado** as variáveis de ambiente obrigatórias ausentes em perfil de produção (`prod`), **Quando** o contexto Spring tenta inicializar, **Então** a inicialização falha rapidamente (*fail-fast*) sem recorrer a credenciais *hardcoded*.

---

### História de Usuário 2 - Frontend Inicial com Resiliência à Inicialização a Frio (Prioridade: P2)

Como usuária acessando o Jardim de Tarefas após período de inatividade do Render Free (~1 min), quero visualizar imediatamente uma interface acolhedora que verifica o estado da API e informa gentilmente que o jardim está acordando, sem telas de erro técnico cruas.

**Por que esta prioridade**: valida o pipeline React + TypeScript + Vite para Cloudflare Workers Static Assets e já entrega a exigência de inicialização a frio amigável da Constituição (Princípio IV).

**Teste independente**: rodar `npm ci && npm run lint && npm run typecheck && npm run build` em `frontend/`; em execução local ou preview, simular resposta lenta/erro de rede e confirmar que o banner acolhedor aparece com *retry* automático até receber `200 OK` de `/api/v1/health`.

**Cenários de Aceite (`AC-*`)**:

1. **AC-008** — **Dado** o projeto em `frontend/` usando React + TypeScript + Vite com `package-lock.json` e dependências aprovadas no `ADR-0005`, incluindo Wrangler `4.176.0`, **Quando** `npm ci && npm run lint && npm run typecheck && npm run build` é executado, **Então** todas as etapas passam sem erros e geram `frontend/dist/`.
2. **AC-009** — **Dado** o frontend carregando e a primeira chamada para `${VITE_API_BASE_URL}/api/v1/health` demorando ou retornando erro de rede/502/503, **Quando** o componente inicial detecta indisponibilidade temporária, **Então** exibe mensagem acolhedora em PT-BR (ex.: *"Acordando seu jardim... isso pode levar até 1 minuto."*), estado acessível (`role="status"` / `aria-live="polite"`) e executa 3 tentativas no total, com esperas de 2 e 4 segundos entre tentativas; após esgotar o limite, mantém disponível o botão manual de tentar novamente.
3. **AC-010** — **Dado** a API respondendo `200 OK`, **Quando** o frontend recebe o status `"UP"`, **Então** exibe tela inicial limpa do "Jardim de Tarefas" informando serviço conectado (sem exibir dados pessoais nem regras de negócio simuladas no cliente).

---

### História de Usuário 3 - Container Render Free (512 MB), Pipeline CI e Documentação Viva (Prioridade: P3)

Como mantenedora do projeto, quero um `Dockerfile` otimizado para Java 25 (Zulu) em 512 MB RAM, o workflow `.github/workflows/ci.yml` validando backend (com PostgreSQL real), frontend, segredos e dependências em PRs para `main`, e `README.md` atualizado com os novos comandos reais.

**Por que esta prioridade**: fecha a definição de pronto da Constituição (Princípios IV, VIII, X e XI) para que todas as próximas specs já nasçam protegidas pelo CI.

**Teste independente**: construir a imagem Docker em `backend/`, inspecionar flags JVM e usuário não-root, e verificar o arquivo `.github/workflows/ci.yml` (rodando em PR para `main`).

**Cenários de Aceite (`AC-*`)**:

1. **AC-011** — **Dado** `backend/Dockerfile` multi-stage, **Quando** a imagem é construída com `docker build backend`, **Então** o builder utiliza `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` com Maven Wrapper `3.9.16`, o runtime utiliza `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`, executa com usuário **não-root**, define as flags `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` e não contém segredos nem artefatos de desenvolvimento. O limite de prontidão de 60 segundos no Render Free será validado por teste E2E após o deploy, na feature `008-polish-e2e-and-deploy`.
2. **AC-012** — **Dado** `.github/workflows/ci.yml`, **Quando** um Pull Request é aberto contra `main` (ou push em `main`), **Então** o pipeline executa: (a) backend `./mvnw -B verify` com PostgreSQL real via *service container*, (b) frontend `npm ci && npm run lint && npm run typecheck && npm run build` e validação de Wrangler `4.176.0` com `npx wrangler deploy --dry-run`, (c) verificação de segredos e dependências **sem plugins extras** em `pom.xml`/`package.json` usando `gitleaks` `8.30.1` (MIT), `npm audit --omit=dev --audit-level=high` com npm `11.12.1` e `osv-scanner` `2.8.0` (Apache-2.0), validando as versões instaladas e analisando `backend/pom.xml` e `frontend/package-lock.json`. Advisory alto/crítico sem correção upstream continua falhando o CI e bloqueia merge; não há supressão automática, e qualquer exceção temporária exige aprovação explícita da usuária com registro do advisory e do risco. As ferramentas são gratuitas, executadas somente no CI e não adicionam plugins/dependências aos manifests. Credenciais permanecem somente em GitHub Secrets/Environments.
3. **AC-013** — **Dado** a conclusão da spec `001`, **Quando** alguém consulta o `README.md`, **Então** a árvore do repositório, os comandos de setup local (`backend/` e `frontend/`), as notas de Windows (`npm.cmd`, `.\mvnw.cmd`), as variáveis de ambiente e o status da spec `001` refletem fielmente a implementação (zero divergência).
4. **AC-014** — **Dado** a verificação de `pom.xml` e `package.json`, **Quando** revisadas as dependências adicionadas, **Então** todas constam na lista aprovada do `ADR-0005`; as versões do backend são fixadas no `pom.xml` (incluindo BOMs com versão explícita e versões explícitas quando aplicável), e as do frontend em `package.json` e `package-lock.json`; nenhuma biblioteca não aprovada ou versão não fixada é introduzida. Não se exige lockfile Maven.
5. **AC-015** — **Dado** revisão estrutural do código gerado no bootstrap, **Quando** analisados os módulos e utilitários em `org.gamifiedtodo`, **Então** classes e métodos são pequenos e coesos (SRP/DRY), seguem a convenção de pacotes do `ADR-0001` e **não** existem interfaces/portas especulativas `1:1` sem integração externa ou variação real prevista (Princípio XII).
6. **AC-016** — **Dado** a configuração `frontend/wrangler.jsonc` e o fluxo Workers Builds, **Quando** o diretório de trabalho `/frontend` executa `npm run build` seguido de `npx wrangler deploy --dry-run`, **Então** Wrangler `4.176.0` valida a configuração e prepara `frontend/dist` como Static Assets com fallback SPA, sem exigir credenciais de deploy nem introduzir lógica dinâmica no Worker. O deploy real utiliza `npx wrangler deploy`; previews utilizam `npx wrangler preview`.

---

### Casos Extremos

- **Backend sem banco no startup de teste local:** testes de integração exigem PostgreSQL real; documentar em `quickstart.md` como subir um container PostgreSQL local em 1 comando (sem *fallback* silencioso para H2 em testes de integração).
- **Neon *scale-to-zero* (latência inicial):** HikariCP deve respeitar `maximum-pool-size: 4` (faixa 3–5) e `connection-timeout: 15000` (15 s), evitando falhas imediatas no primeiro acesso.
- **Endpoints Actuator expostos:** apenas `/actuator/health` deve ficar público; `/actuator/env`, `/actuator/beans`, `/actuator/mappings`, etc., permanecem desabilitados.
- **Renomeação `master` → `main`:** garantir que `ci.yml` aponte para `main`; se a renomeação no GitHub depender de ação manual da usuária, registrar o passo exato no `quickstart.md` / checklist de PR (sem reescrever histórico com *force push* inesperado).

---

## Requisitos *(obrigatório)*

### Requisitos Funcionais

- **FR-001**: O repositório DEVE separar código em `backend/` (Java 25 / Maven `3.9.16` / Spring Boot `4.2.0` / Spring Modulith `2.2.0`, com `<groupId>org.gamifiedtodo</groupId>` em `backend/pom.xml`, substituindo `org.multikoisas`) e `frontend/` (React + TypeScript + Vite), removendo o antigo pacote `org.gamefiedtodo` e padronizando o pacote base em `org.gamifiedtodo`.
- **FR-002**: O backend DEVE declarar exatamente os 6 módulos (`identity`, `tasks`, `gamification`, `garden`, `avatar`, `shop`) com validação automatizada de fronteiras via `ModularityTests`.
- **FR-003**: O backend DEVE expor dois endpoints públicos sem dados sensíveis: `GET /api/v1/health` (*liveness* leve, sem consultar o PostgreSQL, payload `{ "status": "UP", "service": "gamified-to-do" }`) e `GET /actuator/health` (*readiness* incluindo PostgreSQL). A rota `/actuator/health` DEVE ser atendida por um controller MVC que consulta a agregação de saúde do `HealthEndpoint` do Actuator; a exposição HTTP nativa do endpoint `health` DEVE ser excluída (`management.endpoints.web.exposure.exclude=health`) para evitar duas rotas concorrentes. `management.endpoint.health.show-details` DEVE permanecer como `never`. Quando pronto, responder `200` somente com `status: UP`; caso contrário, responder `503` com `application/problem+json`, `title` `Serviço indisponível` e `detail` `A aplicação não está pronta para atender solicitações.`, sem detalhes dos componentes.
- **FR-004**: O backend DEVE configurar `@RestControllerAdvice` global (em `org.gamifiedtodo.shared.web`) e `AccessDeniedHandler` (delegando ao mesmo formatador `ProblemDetail` RFC 9457) para erros HTTP/validação e bloqueios de segurança (`400`, `403`, `404` e `500`), com `Content-Type: application/problem+json`, mensagens em PT-BR e sem *stack trace* ou detalhe interno, evitando tratamento duplicado nos controladores (Princípio XII). O adaptador MVC de readiness DEVE usar o mesmo formatador compartilhado para a resposta `503`; o `@RestControllerAdvice` não é responsável por transformar a resposta normal produzida pelo endpoint Actuator.
- **FR-005**: O backend DEVE configurar CORS restrito às origens exatas em `APP_ALLOWED_ORIGINS` (com `allowCredentials = true`), manter habilitados sem customizações os cabeçalhos de segurança padrão do Spring Security `7.2.0` e configurar `.anyRequest().denyAll()`, liberando explicitamente apenas `/api/v1/health`, `/actuator/health` e — somente fora de `prod` — `/v3/api-docs/**`, `/swagger-ui.html` e `/swagger-ui/**` (migração para `.anyRequest().authenticated()` prevista na spec `002`).
- **FR-006**: O backend DEVE configurar `springdoc-openapi-starter-webmvc-ui:3.1.1` com metadados PT-BR e schema OpenAPI 3 válido em `/v3/api-docs` nos perfis fora de `prod` (`local`/`dev`/`test`), incluindo um schema `ProblemDetail` reutilizável e respostas `400`, `403`, `404` e `500` com `application/problem+json`; `/actuator/health` também documenta `503` com esse tipo de conteúdo, título e detalhe definidos em FR-003. Em `prod`, `springdoc.api-docs.enabled=false` e `springdoc.swagger-ui.enabled=false` por padrão.
- **FR-007**: O frontend DEVE consumir `VITE_API_BASE_URL` para checar `/api/v1/health`, exibir feedback amigável de *cold start* com 3 tentativas no total e esperas limitadas de 2 e 4 segundos, oferecendo novamente o botão manual após o limite, e passar em `lint`, `typecheck` e `build`.
- **FR-008**: O repositório DEVE conter `backend/Dockerfile` com as tags Zulu 25 e Maven Wrapper 3.9.16 exatos aprovados no ADR-0005 (runtime não-root, JVM 512 MB), `.github/workflows/ci.yml` (branch `main`, PostgreSQL *service container*, `gitleaks` + `npm audit --omit=dev --audit-level=high` + `osv-scanner` fixados por versão, sem plugins extras nos manifestos e com credenciais apenas via GitHub Secrets/Environments) e `README.md` atualizado. As dependências frontend usam exclusivamente as versões exatas aprovadas no ADR-0005.
- **FR-009**: Nenhuma tabela de negócio (usuárias, tarefas, carteiras, jardins, avatares ou lojas), nenhuma moeda, nenhum endpoint de domínio e nenhuma dependência fora do `ADR-0005` DEVE ser criada nesta spec.
- **FR-010**: O frontend DEVE ser publicável por Cloudflare Workers Builds como Static Assets a partir de `frontend/`, com `npm run build`, `npx wrangler deploy` e `npx wrangler preview`; `frontend/wrangler.jsonc` DEVE apontar `assets.directory` para `./dist` e habilitar fallback SPA. Wrangler DEVE estar fixado em `4.176.0` como dependência de desenvolvimento aprovada no ADR-0005. `VITE_API_BASE_URL` é configurada em build e a origem pública do frontend DEVE ser explicitamente permitida em `APP_ALLOWED_ORIGINS`; nenhum token ou segredo Cloudflare pode ser versionado.

### Entidades Principais *(incluir se a feature envolver dados)*

- Nesta spec **não** há entidades de negócio. Apenas a tabela técnica `event_publication` (gerenciada via migração Flyway `V0001__platform_event_publication.sql`, com auto-criação do Spring Modulith desativada e sem dados pessoais).

---

## Critérios de Sucesso *(obrigatório)*

### Resultados Mensuráveis

- **SC-001**: `./mvnw -B verify` em `backend/` passa 100% em ambiente limpo com PostgreSQL real, incluindo `ModularityTests`, testes de `/api/v1/health`, readiness `/actuator/health` nos estados `200` e `503`, `ProblemDetail`, CORS e contrato `/v3/api-docs`.
- **SC-002**: `npm ci && npm run lint && npm run typecheck && npm run build` em `frontend/` passa 100% com zero erros de TypeScript ou lint.
- **SC-003**: A imagem Docker construída em `backend/` roda com usuário não-root, JVM ajustada para 512 MB (`-XX:MaxRAMPercentage=70 -XX:+UseSerialGC`) e responde `200 OK` em `/api/v1/health` em teste local. O limite de até 60 segundos no ambiente Render Free será medido em teste E2E após o deploy, na feature `008-polish-e2e-and-deploy`.
- **SC-004**: Pipeline `ci.yml` verde em PR para `main`, incluindo verificação de segredos e dependências.
- **SC-005**: Para cada endpoint entregue, método, rota, códigos HTTP, tipos de conteúdo e schemas documentados no OpenAPI correspondem ao comportamento implementado; os comandos de setup/teste, variáveis de ambiente, estrutura e CI descritos no `README.md` correspondem aos arquivos entregues.

---

## Premissas

- **Nota para `/speckit-plan` (`plan.md`):** registrar a troca de `<groupId>org.multikoisas</groupId>` para `<groupId>org.gamifiedtodo</groupId>` em `backend/pom.xml` (e manter `<artifactId>gamified-to-do</artifactId>`).
- Todas as dependências iniciais de `backend/pom.xml` e `frontend/package.json` seguem o [ADR-0005](../../docs/adr/0005-stack-dependencias-e-free-tier.md) já aprovado.
- **Nota sobre starters Boot 4.2:** caso algum starter modularizado do Boot `4.2.0` (ex.: `spring-boot-starter-restclient` ou `spring-boot-starter-jdbc`) apresente nome distinto no Maven Central durante o `/speckit-plan` ou build, o Copilot deve confirmar o artefato oficial equivalente **do mesmo Boot `4.2.0`** e registrar em `plan.md` antes de prosseguir (Princípio XI).
- A integração com **Resend Free**, JWT, cookies e endpoints LGPD será especificada e implementada na **`specs/002-identity-auth-lgpd`** — não nesta spec `001`.
- Os comandos de *lint* / *typecheck* em `frontend/package.json` usarão `eslint` e `tsc --noEmit` (zero dependência extra não aprovada).
- A configuração dos serviços em nuvem (Cloudflare Workers Static Assets, Render Free, Neon Free) é preparada aqui via `wrangler.jsonc`, `Dockerfile` e `README`; deploy e validação E2E final em produção são concluídos em `008-polish-e2e-and-deploy` (ou progressivamente conforme a usuária desejar). A usuária informou que backend e tabelas de banco já estão publicados em Render e Neon; este repositório não contém valores de variáveis de ambiente.
