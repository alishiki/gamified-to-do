# AGENTS.md — Guia Rápido de Agentes (`gamified-to-do`)

Instruções curtas e objetivas para **GitHub Copilot (IntelliJ + Spec Kit)** e **Gemini/Antigravity**. Objetivo: máxima aderência à Constituição com **economia de contexto**.

---

## 1. Hierarquia e Ordem de Leitura (leia apenas o necessário)

1. [`.specify/memory/constitution.md`](./.specify/memory/constitution.md) — regras *NON-NEGOTIABLE*.
2. Apenas os ADRs em `docs/adr/` ligados à spec ativa (ex.: `0001`, `0002`, `0005` para `001-platform-bootstrap`).
3. Spec ativa apontada em `.specify/feature.json` → `specs/NNN-feature/spec.md` (+ `plan.md` / `tasks.md`).
4. Arquivos de código **somente** dos módulos listados na spec (não varrer o repositório inteiro).

---

## 2. Convenções Obrigatórias

- **Idioma (Princípio I):**
  - **Inglês:** código, pacotes (`org.gamifiedtodo`), classes, métodos, rotas `/api/v1/...`, DTOs/JSON, tabelas/colunas SQL e nomes de testes.
  - **Português (BR):** docs (`README.md`, PRD, specs, ADRs), critérios `AC-*`, descrições OpenAPI/Swagger, comentários, mensagens `ProblemDetail` e textos de UI, tal como as perguntas e respostas no chat.
- **Fronteiras e pacotes (Princípios III e XII / ADR-0001):** apenas 6 módulos Spring Modulith (`identity`, `tasks`, `gamification`, `garden`, `avatar`, `shop`). Proibido acessar repositório/tabela de outro módulo; respeitar o DAG do `ADR-0001`. Convenção por módulo: raiz `org.gamifiedtodo.<module>` (API pública, DTOs e eventos), `...<module>.internal` (controllers, repositórios e lógica interna) e `org.gamifiedtodo.shared.web` (`@RestControllerAdvice` global).
- **SOLID, Clean Code e YAGNI (Princípio XII):** classes e métodos pequenos com responsabilidade única (**SRP**), sem lógica duplicada (**DRY**), tratamento global de erros via `@RestControllerAdvice` (`ProblemDetail` RFC 9457) e interfaces/portas **somente** para integrações externas ou variação real prevista (zero interfaces `1:1` especulativas).
- **Persistência (ADR-0002):** `NamedParameterJdbcTemplate` + migrations Flyway imutáveis + `@Transactional` + `WHERE user_id = :userId` + `ON DELETE CASCADE` para *hard delete* LGPD.
- **Dados sintéticos (Princípio VII):** **nunca** inserir e-mails reais, nomes civis, senhas, tokens, dumps ou logs reais em prompts, specs, exemplos Swagger, commits ou testes (usar `@sintetico.test` / `example.com`).
- **Após cada implementação nova de funcionalidade**, atualizar o manual de instruções "quickstart.md" (para cada `specs/NNN-feature/quickstart.md`) com comandos, variáveis e resultados esperados para validação local.
- **Deploy frontend:** Workers Builds executa na raiz `/frontend`; preservar `wrangler.jsonc`, a versão fixada de Wrangler e a variável pública de build `VITE_API_BASE_URL`. Nunca versionar tokens Cloudflare; a origem final deve ser permitida exatamente em `APP_ALLOWED_ORIGINS`.
---

## 3. Fluxo Spec Kit no IntelliJ + Copilot

1. A spec já vem refinada do Gemini/Antigravity em `specs/NNN-feature/spec.md` (não sobrescrever com `/speckit-specify`).
2. Rodar `/speckit-clarify` (obrigatório antes do plano; `/speckit-checklist` opcional como revisão) → `/speckit-plan` → `/speckit-tasks` → `/speckit-analyze` → `/speckit-implement`.
3. **TDD obrigatório (Princípio VIII):** teste falhando referenciando `AC-*` no nome ou comentário → código mínimo → refatorar.
4. **Registro de execução obrigatório:** no `/speckit-implement`, marcar cada tarefa `[x]` em `tasks.md` somente depois de implementar e validar seus critérios; tarefas incompletas ou bloqueadas permanecem `[ ]`, com o bloqueio registrado.
5. Ao concluir cada fase, registrar em `tasks.md` a data, os IDs concluídos, as verificações/comandos executados e o resultado. Não registrar segredos, credenciais ou dados pessoais nas evidências.
6. No mesmo PR: atualizar **`README.md`** e **Swagger/OpenAPI** sempre que arquitetura, setup, rotas, DTOs, erros ou suboperadores mudarem (Princípio X).

---

## 4. Comandos Oficiais

- **Windows PowerShell:** preferir `npm.cmd` (evita bloqueio de `npm.ps1`) e `.\mvnw.cmd` (scripts `.sh` do Spec Kit requerem Git Bash/WSL).
- **Backend (a partir da spec `001`):**
  - Linux/macOS/CI: `cd backend && ./mvnw -B verify`
  - Windows PowerShell: `cd backend; .\mvnw.cmd -B verify`
- **Frontend (a partir da spec `001`):**
  - Linux/macOS/CI: `cd frontend && npm ci && npm run lint && npm run typecheck && npm run build`
  - Windows PowerShell: `cd frontend; npm.cmd ci; npm.cmd run lint; npm.cmd run typecheck; npm.cmd run build`

---

## 5. Paradas Obrigatórias (pergunte antes de agir)

Pare e peça confirmação da usuária se precisar:
- adicionar, atualizar, substituir ou remover qualquer dependência ou versão fora do `ADR-0005` (Princípio XI);
- alterar fórmula econômica, gatilho de medalha ou regra de nível (exige novo ADR);
- tocar em coleta adicional de dados pessoais, retenção, compartilhamento, suboperador ou menores de 18 anos (Princípio VII);
- desviar do escopo da `spec.md` ou das `tasks.md` aprovadas, ou criar abstrações/interfaces especulativas fora do Princípio XII.
