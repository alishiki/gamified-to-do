# ADR-0001 — Arquitetura em Monólito Modular, Fronteiras e Layout do Repositório

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios I, II, III, IV, XII

---

## Contexto

O `gamified-to-do` precisa manter regras de negócio centralizadas no backend, rodar no **Render Free** (0.1 CPU / 512 MB RAM) com um único banco **Neon Free** e permitir evolução independente por feature via Spec-Driven Development (SDD) com **IntelliJ IDEA + GitHub Copilot + Spec Kit**.

Além disso, o repositório atual nasceu com `pom.xml` e `src/main/java/org/gamefiedtodo/Main.java` (typo) na raiz e branch padrão `master`, enquanto o template multi-camada do Spec Kit e a Constituição (`main`, `gamified-to-do`) favorecem separação clara entre backend e frontend.

---

## Decisão

1. **Monólito Modular** com **Spring Modulith 2.2.0**, implantado como um único serviço Docker e usando um único PostgreSQL, dividido em exatamente **6 módulos** sob o pacote base `org.gamifiedtodo`:
   - `identity` — autenticação, tokens, verificação/reset de e-mail, consentimentos, exportação e exclusão LGPD.
   - `tasks` — listas nomeáveis, tarefas, subtarefas, *soft-delete* e histórico de concluídas.
   - `gamification` — cálculo *server-authoritative* de XP/moedas/medalhas, 7 níveis estáticos e ledgers imutáveis.
   - `garden` — catálogo e inventário de sementes/aceleradores, slots JSON, crescimento e frases vitoriosas.
   - `avatar` — catálogo e inventário de cosméticos 2D, estado JSON em camadas e falas/poses determinísticas.
   - `shop` — Loja de Roupas, Loja de Sementes & Aceleradores, Loja de Dopamina (catálogo por usuária + resgates) e histórico de compras.

2. **Pacote compartilhado mínimo (`shared`):** apenas utilitários técnicos sem domínio — destacando-se o handler global de erros com **`@RestControllerAdvice`** (`GlobalExceptionHandler` emitindo `ProblemDetail` RFC 9457), configuração de relógio UTC (`Clock`) e metadados OpenAPI. Nenhum repositório ou regra de negócio vive em `shared`.

   **Convenção interna de pacotes (por módulo):**
   - `org.gamifiedtodo.<module>` — API pública do módulo (serviços concretos públicos, DTOs/records de entrada e saída, eventos de domínio e eventuais SPIs com múltiplas implementações reais).
   - `org.gamifiedtodo.<module>.internal` — controllers REST, repositórios JDBC, `RowMapper`s, regras internas e adaptadores (não acessíveis por outros módulos; verificado pelo Spring Modulith `2.2.0`).
   - **DIP / YAGNI (Princípio XII):** **não** criar interfaces `1:1` para serviços internos de um único módulo sem integração externa nem variação real prevista. Interfaces são reservadas a:
     - integrações externas com substituição real (ex.: `EmailSender` em `identity`, com adaptador HTTPS para **Resend Free** em produção e *stub* em `local`/`test`);
     - contratos com múltiplas implementações reais entre módulos para evitar ciclos (`UserOnboardingContributor` e `UserDataPort`, implementados pelos módulos de domínio).

3. **Grafo de dependências acíclico (DAG) obrigatório:**
   - `tasks` publica eventos de domínio (`SubtaskCompletedEvent`, `TaskCompletedEvent`, `ListCompletedEvent`) consumidos por `gamification` via `@ApplicationModuleListener` (ou listener transacional no mesmo commit usando o suporte do Spring Modulith 2.2 — ver nota abaixo).
   - `shop` consome apenas as **APIs públicas** (classes de serviço concretas expostas na raiz do módulo, sem interfaces `1:1` especulativas) de `gamification` (débito atômico de moedas/medalhas), `garden` (conceder semente/acelerador) e `avatar` (desbloquear cosmético).
   - `gamification`, `garden`, `avatar` e `tasks` **não** conhecem `shop` nem acessam tabelas ou repositórios de outros módulos.
   - Para **onboarding** (sementes iniciais, cosméticos base, catálogo padrão de Dopamina) e **direitos LGPD (art. 18 — exportação e exclusão em cascata)**, `identity` define portas SPI (`UserOnboardingContributor` e `UserDataPort`) implementadas pelos demais módulos. Isso mantém a direção de dependência acíclica e evita que `identity` importe serviços internos de cada domínio.
   - A integridade das fronteiras é validada automaticamente por teste JUnit (`ApplicationModules.of(GamifiedTodoApplication.class).verify()`).

```mermaid
flowchart TD
    tasks["tasks"] -->|"eventos: Subtask/Task/ListCompleted"| gamification["gamification"]
    shop["shop"] -->|"API publica: WalletCommandService"| gamification
    shop -->|"API publica: GardenInventoryService"| garden["garden"]
    shop -->|"API publica: AvatarCosmeticService"| avatar["avatar"]
    tasks -->|"implementa SPI"| identity["identity (auth + SPI onboarding/LGPD)"]
    gamification -->|"implementa SPI"| identity
    garden -->|"implementa SPI"| identity
    avatar -->|"implementa SPI"| identity
    shop -->|"implementa SPI"| identity
```

> **Nota sobre consistência imediata na UX:** eventos entre `tasks` e `gamification` devem concluir de forma **transacional e confiável**. Quando o cliente conclui uma subtarefa e quer receber o novo XP/moedas/medalhas na mesma resposta, a coordenação ocorrerá de forma síncrona dentro da mesma transação via evento `ApplicationEventPublisher` (listener `@EventListener` síncrono transacional ou `WalletCommandService` registrado como evento persistido no **Spring Modulith 2.2**). A escolha exata (síncrona transacional vs `event_publication` outbox) será travada em `specs/004-gamification-engine/plan.md`, mantendo **atomicidade total** exigida pelo Princípio V.

4. **Layout do monorepo:** pastas separadas `backend/` e `frontend/`, preservando `.specify/`, `.github/`, `docs/` e `specs/` na raiz:
   ```text
   gamified-to-do/
   ├── .github/
   │   ├── skills/           # Skills Spec Kit (Copilot)
   │   └── workflows/ci.yml  # CI backend + frontend + segredos
   ├── .specify/             # Constituição, templates e scripts SDD
   ├── backend/              # Java 25, Maven Wrapper (3.9.16), Spring Boot 4.2, Dockerfile
   │   ├── pom.xml
   │   └── src/
   │       ├── main/java/org/gamifiedtodo/{identity,tasks,gamification,garden,avatar,shop}/
   │       ├── main/resources/db/migration/
   │       └── test/java/org/gamifiedtodo/
   ├── frontend/             # React + TypeScript + Vite (Cloudflare Workers Static Assets)
   │   ├── public/assets/    # SVGs modulares estáticos em camadas
   │   └── src/
   ├── docs/                 # PRD, ADRs, documentos LGPD
   ├── specs/                # specs/NNN-feature/spec.md (+ plan/tasks/contracts)
   ├── AGENTS.md
   └── README.md
   ```
   A migração física de `pom.xml`/`src/` para `backend/` e a correção de `org.gamefiedtodo` → `org.gamifiedtodo` acontecem na **spec `001-platform-bootstrap`** (nenhum código é movido fora de spec aprovada).

5. **Branch padrão:** renomear `master` → `main` (local e remoto `origin/main`, atualizando a branch default no GitHub) durante a inicialização da spec `001-platform-bootstrap`, alinhando o repositório ao Princípio VIII.

6. **Convenção de idiomas (Princípio I):** código, pacotes, classes, métodos, rotas `/api/v1/...`, campos JSON, tabelas/colunas SQL e testes em **inglês**; documentação, specs, ADRs, `AC-*`, descrições Swagger/OpenAPI, mensagens de erro (`ProblemDetail`) e textos de UI em **português (BR)**.

---

## Alternativas Descartadas

- **Microsserviços:** inviável para o Render Free (múltiplos containers/RAM), complexidade distribuída desnecessária e latência/egress extras no Neon Free.
- **Backend na raiz + `frontend/`:** menor movimentação inicial, porém gera assimetria com o template multi-camada do Spec Kit e polui a raiz do repositório com arquivos Maven ao lado de docs/SDD.
- **Acesso cruzado a tabelas/repositórios:** proibido pelo Princípio III; dificulta testes isolados e evolui rapidamente para acoplamento descontrolado.

---

## Consequências

- **Positivas:** fronteiras verificadas automaticamente em build (`ci.yml`), evolução limpa por spec/módulo, zero risco de ciclos arquiteturais e implantação simples em um único container.
- **Custos / Atenções:** exige atenção nas fronteiras ao escrever código com Copilot (o `AGENTS.md` reforça essa disciplina) e um ajuste único de configuração no IntelliJ e no `ci.yml` (`working-directory: backend`) na spec `001`.
