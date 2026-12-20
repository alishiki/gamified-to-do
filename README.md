# `gamified-to-do` — Jardim de Tarefas

Aplicação web de **lista de tarefas gamificada saudável** construída com **Spec-Driven Development (SDD)**, backend centralizador em **Java 25 + Spring Boot 4.2 + Spring Modulith 2.2** e frontend leve em **React + TypeScript + Vite** com SVGs em camadas.

> [!NOTE]
> **Estado atual do projeto:** Fases 1–3, 5 e 7 da spec `001-platform-bootstrap` entregues. O frontend está publicado no Cloudflare Workers e o backend no Render; a validação visual manual (T041), o refinamento transversal da Fase 6 e a correção da origem CORS de produção permanecem pendentes. A implementação segue no **IntelliJ IDEA** via **GitHub Copilot + GitHub Spec Kit**.

---

## 1. Visão Geral e Arquitetura

```mermaid
flowchart LR
    U["Navegador (Usuario 18+)"] --> CF["Cloudflare Workers Static Assets (React + TS + Vite + SVGs)"]
    CF -->|"REST HTTPS / JWT em memoria / Cookie SameSite=None"| RD["Render Free (Docker / Java 25 Zulu / 512 MB)"]
    RD -->|"JDBC + HikariCP (3-5) / sslmode=require"| NE["Neon Free (PostgreSQL / US East)"]
    RD -->|"REST HTTPS (verificacao e reset)"| RS["Resend Free (E-mail transacional / US)"]
```

### Módulos do Backend (Monólito Modular — Spring Modulith 2.2)

```mermaid
flowchart TD
    tasks["tasks (listas, tarefas, subtarefas)"] -->|"eventos de dominio"| gamification["gamification (XP, moedas, medalhas, niveis, ledgers)"]
    shop["shop (roupas, sementes, dopamina)"] -->|"API publica"| gamification
    shop -->|"API publica"| garden["garden (slots, plantas, aceleradores, frases)"]
    shop -->|"API publica"| avatar["avatar (SVG camadas JSON, falas)"]
    tasks -->|"SPI onboarding / LGPD"| identity["identity (auth, JWT, refresh, e-mail, LGPD)"]
    gamification -->|"SPI onboarding / LGPD"| identity
    garden -->|"SPI onboarding / LGPD"| identity
    avatar -->|"SPI onboarding / LGPD"| identity
    shop -->|"SPI onboarding / LGPD"| identity
```

- **Server-authoritative:** o backend concentra regras, cálculos de XP/moedas/medalhas, validação de preços e transações atômicas; o frontend exibe estado e envia apenas intenções.
- **Idiomas (Princípio I):** código, rotas (`/api/v1/...`), JSON, SQL e testes em **inglês**; documentação, specs, ADRs, critérios `AC-*`, erros (`ProblemDetail`), OpenAPI e UI em **português (BR)**.

---

## 2. Stack e Infraestrutura *Free Tier*

| Camada | Stack / Versão Travada | Hosting / Limite Principal |
| --- | --- | --- |
| Backend | **Java 25 (Zulu)**, builder `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23`, runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`, **Maven Wrapper `3.9.16`**, **Spring Boot `4.2.0`**, **Spring Security `7.2.0`**, **Spring Modulith `2.2.0`**, **`NamedParameterJdbcTemplate`**, **Flyway**, **springdoc-openapi `3.1.1`** | **Render Free** (0.1 CPU / 512 MB RAM, 750 h/mês, `US East`) |
| Banco | **PostgreSQL** | **Neon Free** (1 GB, 100 CU-hours/mês, 5 GB egress, *scale-to-zero* 5 min, PITR 6 h, `US East`) |
| Frontend | **React/React DOM `19.3.1`**, **TypeScript `6.0.3`**, **Vite `8.4.4`**, **`@vitejs/plugin-react` `6.3.1`**, ESLint, plugins e Wrangler nas versões exatas do [ADR-0005](./docs/adr/0005-stack-dependencias-e-free-tier.md), mais SVGs modulares | **Cloudflare Workers Static Assets** (assets estáticos gratuitos e ilimitados; deploy via Workers Builds) |
| E-mail | **Resend Free** via `RestClient` nativo (sem SDK extra) | 3.000 e-mails/mês, 100/dia (`US`) |
| CI/CD | **GitHub Actions** (`ci.yml` com PostgreSQL *service container* e dry-run Wrangler) + **Cloudflare Workers Builds** | CI em PRs/merges para `main`; deploy e previews via Wrangler |

**Política de vulnerabilidades prevista na spec `001`:** advisory alto/crítico de dependência de produção falha `npm audit` e bloqueia o CI mesmo sem correção upstream; não há supressão automática. Uma exceção exige aprovação explícita da usuária e registro do advisory e do risco.

---

## 3. Estrutura do Repositório (alvo pós-spec `001`)

```text
gamified-to-do/
├── .github/
│   ├── skills/              # Skills Spec Kit (GitHub Copilot)
│   └── workflows/ci.yml     # CI de backend, frontend e segurança
├── .specify/                # Constituição v1.2.1, templates e scripts SDD
├── backend/                 # Java 25, Spring Boot, seis módulos e API de saúde
├── frontend/                # React + TypeScript + Vite + Wrangler
│   └── wrangler.jsonc       # Publicação de dist/ como Static Assets com fallback SPA
├── docs/
│   ├── prd.md
│   ├── adr/                 # 0001 a 0006 (Accepted)
│   └── lgpd/                # Política rascunho v1.0.0 e resposta a incidentes
├── specs/
│   └── 001-platform-bootstrap/ # spec, plano, tarefas, contrato e quickstart
├── AGENTS.md                # Guia rápido para Copilot e Antigravity
└── README.md
```

---

## 4. Setup Local (Pré-requisitos e Notas Windows)

- **Ferramentas:** Java `25` (Zulu para paridade com o container Docker), Maven Wrapper `3.9.16`, Node.js `24.15.0`, npm `11.12.1`, Docker (opcional para subir PostgreSQL local/imagem) e Git Bash (para scripts `.sh` do Spec Kit no Windows).
- **Windows PowerShell (`ExecutionPolicy`):** se `npm` estiver bloqueado, use **`npm.cmd`** (ex.: `npm.cmd ci`, `npm.cmd run build`).
- **Comandos de validação:**
  - Backend: `cd backend && ./mvnw -B verify` (no PowerShell: `.\mvnw.cmd -B verify`)
  - Frontend: `cd frontend && npm ci && npm run lint && npm run typecheck && npm run build`
- **Docker:** na raiz, construa a imagem com `docker build -t gamified-to-do-backend .\backend`. O container usa o runtime Zulu 25 aprovado, executa como usuário não-root e limita a JVM a 70% da memória disponível; para subir localmente, forneça as variáveis `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` e `APP_ALLOWED_ORIGINS` apontando para um PostgreSQL acessível pelo container.
- **CI:** `.github/workflows/ci.yml` roda em pull requests e pushes para `main`, valida o backend contra PostgreSQL 16, fixa Node.js/npm nas versões aprovadas e executa lint, typecheck, build, Gitleaks, OSV-Scanner e `npm audit`. Credenciais reais não são necessárias nos jobs; a senha do service container é sintética.
- **Swagger / OpenAPI:** disponível em `/swagger-ui.html` e `/v3/api-docs` fora do perfil `prod` (descrições em PT-BR; nomes/campos em inglês; exemplos apenas com dados sintéticos).
- **Saúde da API:** `GET /api/v1/health` retorna `200` sem consultar o banco. `GET /actuator/health` consulta a agregação `HealthEndpoint` do Actuator e retorna somente `status: UP` quando pronto ou `503 application/problem+json` com título `Serviço indisponível` quando não estiver pronto. A exposição HTTP nativa do Actuator para `health` fica excluída; o endpoint técnico é mantido somente para JMX e os detalhes dos componentes não são enviados na resposta HTTP.

### Variáveis de Ambiente Planejadas (nunca commitar valores reais)

| Variável | Obrigatória em prod | Finalidade |
| --- | --- | --- |
| `DB_HOST` | Sim | Host do PostgreSQL |
| `DB_PORT` | Não (5432) | Porta do PostgreSQL |
| `DB_NAME` | Sim | Nome do banco |
| `DB_USERNAME` | Sim | Usuário do banco |
| `DB_PASSWORD` | Sim | Senha do banco |
| `APP_ALLOWED_ORIGINS` | Sim | Origem exata do frontend para CORS (nunca `*`) |
| `JWT_SECRET` (ou par de chaves) | Sim (spec `002`) | Assinatura do *access token* JWT (15 min) |
| `RESEND_API_KEY` | Sim (spec `002`) | Chave da API do Resend Free (perfil `local`/`test` usa stub) |
| `RESEND_FROM_EMAIL` | Sim (spec `002`) | Remetente transacional verificado |
| `APP_FRONTEND_BASE_URL` | Sim (spec `002`) | URL base para links de verificação e redefinição de senha |
| `VITE_API_BASE_URL` | Sim (frontend) | `https://gamified-to-do-rv1u.onrender.com` |

### Deploy do frontend no Cloudflare Workers

No fluxo **Workers Builds**, conecte o repositório `alishiki/gamified-to-do` e configure:

| Campo | Valor |
| --- | --- |
| Project name | `gamified-to-do` |
| Root directory | `/frontend` |
| Build command | `npm run build` |
| Deploy command | `npx wrangler deploy` |
| Preview command | `npx wrangler preview` |

URLs de produção informadas pela usuária:

| Serviço | URL |
| --- | --- |
| API Render | `https://gamified-to-do-rv1u.onrender.com` |
| Frontend Workers | `https://gamified-to-do.skimpara.workers.dev` |

O build gera `frontend/dist`; `frontend/wrangler.jsonc` publica esse diretório como assets estáticos e direciona rotas SPA sem arquivo correspondente para `index.html`. No ambiente de build do Cloudflare, configure `VITE_API_BASE_URL=https://gamified-to-do-rv1u.onrender.com`. É uma variável pública incorporada ao JavaScript do navegador, não uma credencial. No Render, configure `APP_ALLOWED_ORIGINS=https://gamified-to-do.skimpara.workers.dev` (além de outras origens necessárias, se houver). O token de deploy é gerenciado pelo Cloudflare e não deve ser copiado para arquivos do repositório.

O diretório `/frontend` contém `.nvmrc` para Node.js `24.15.0` e `package.json` fixa `npm@11.12.1` em `packageManager`, para alinhar Workers Builds às versões usadas no CI.

O backend e o banco continuam no Render e Neon. Conforme informado pela usuária em 2026-12-19, o backend já foi publicado no Render, as tabelas foram criadas no Neon e algumas variáveis de ambiente foram configuradas nesses serviços; nenhum valor ou segredo é armazenado neste repositório. As requisições dos assets estáticos são gratuitas e ilimitadas; somente lógica dinâmica futura executada no Worker usará a quota de invocações Workers.

**Verificação de produção em 2026-12-19:** `/actuator/health` no Render respondeu `{"status":"UP"}` (readiness incluindo o banco) e `/api/v1/health` respondeu `UP`. O HTML e o bundle do Worker foram acessíveis, e o bundle contém a URL da API Render. Porém, uma requisição à API com `Origin: https://gamified-to-do.skimpara.workers.dev` respondeu `403 Invalid CORS request`; a origem precisa ser incluída em `APP_ALLOWED_ORIGINS` no Render para que o navegador consiga consultar a API. Depois de salvar a variável, o Render reinicia o serviço; repita o teste de origem e recarregue o Worker.

---

## 5. Fluxo Spec-Driven Development (SDD)

```mermaid
flowchart LR
    A["Gemini / Antigravity"] -->|"PRD, ADRs e specs/NNN/spec.md (AC-*)"| B["IntelliJ IDEA + GitHub Copilot"]
    B -->|"/speckit-clarify -> /speckit-plan -> /speckit-tasks -> /speckit-analyze"| C["/speckit-implement (TDD por AC-*)"]
    C --> D["README.md + OpenAPI atualizados no mesmo PR"]
    D --> E["CI verde (main) + Deploy"]
```

    Durante `/speckit-implement`, marque cada tarefa `[x]` somente após sua validação. Ao concluir cada fase, registre em `tasks.md` a data, as tarefas concluídas, as verificações executadas e o resultado; não inclua segredos, credenciais ou dados pessoais.

### Progresso das Specs

| Spec | Título | Status |
| --- | --- | --- |
| `001` | [platform-bootstrap](./specs/001-platform-bootstrap/spec.md) | Fases 1–3, 5 e 7 entregues; T041, T065 (CORS de produção) e Fase 6 pendentes |
| `002` | `identity-auth-lgpd` | Planejada |
| `003` | `task-lists-and-tasks` | Planejada |
| `004` | `gamification-engine` | Planejada |
| `005` | `garden-and-plants` | Planejada |
| `006` | `avatar-customization` | Planejada |
| `007` | `shops-and-dopamine` | Planejada |
| `008` | `polish-e2e-and-deploy` | Planejada |

---

## 6. Privacidade, Suboperadores e LGPD

- **Público:** maiores de 18 anos (autodeclarado no cadastro).
- **Minimização:** coletamos apenas e-mail, hash de senha e apelido opcional (zero gênero, nome civil, CPF ou dados sensíveis).
- **Direitos da titular (art. 18):** exportação JSON, correção, revogação de consentimento opcional e **exclusão irreversível em cascata (*hard delete*)** de todos os registros da conta (sem histórico individualizado).
- **Suboperadores / Transferência Internacional (art. 33 LGPD):** **Cloudflare Workers Static Assets** (edge global, interface estática sem PII em repouso ou lógica dinâmica no Worker), **Render Free** (`US East`), **Neon Free** (`US East`, PITR 6 h) e **Resend Free** (`US`, e-mail transacional — ver risco residual documentado no [ADR-0004](./docs/adr/0004-autenticacao-seguranca-e-lgpd.md)).
- **Incidentes (art. 48 / Res. CD/ANPD nº 15/2024):** ver [procedimento-incidentes.md](./docs/lgpd/procedimento-incidentes.md) (retenção mínima de 5 anos sem PII excessivo).
- **Política de Privacidade (rascunho v1.0.0):** ver [politica-privacidade-rascunho.md](./docs/lgpd/politica-privacidade-rascunho.md).

---

## 7. Documentação de Referência

- [Constituição v1.2.1](./.specify/memory/constitution.md)
- [PRD](./docs/prd.md)
- [ADR-0001 — Monólito Modular e Repositório](./docs/adr/0001-arquitetura-monolito-modular-e-repositorio.md)
- [ADR-0002 — Persistência JDBC, Flyway, Atomicidade e Hard Delete](./docs/adr/0002-persistencia-flyway-e-ledger-atomico.md)
- [ADR-0003 — XP, Moedas, Medalhas, Níveis e Gamificação Saudável](./docs/adr/0003-regras-xp-moedas-medalhas-e-niveis.md)
- [ADR-0004 — Autenticação, Segurança, E-mail e LGPD](./docs/adr/0004-autenticacao-seguranca-e-lgpd.md)
- [ADR-0005 — Stack, Dependências Aprovadas e Free Tier](./docs/adr/0005-stack-dependencias-e-free-tier.md)
- [ADR-0006 — Assets SVG em Camadas e Interações Determinísticas](./docs/adr/0006-assets-svg-camadas-e-contrato-frontend.md)
- [AGENTS.md](./AGENTS.md)
