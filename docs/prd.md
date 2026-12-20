# PRD — `gamified-to-do` (Jardim de Tarefas)

**Status:** Aprovado para início das specs verticais  
**Versão:** 1.0.0  
**Data:** 2026-12-18  
**Referências normativas:** [constitution.md](../.specify/memory/constitution.md) · [ADRs](./adr/)

> Este documento define **o quê** e **por quê**. Decisões técnicas, fórmulas matemáticas e contratos de segurança/LGPD vivem nos ADRs em `docs/adr/` e nas specs em `specs/NNN-feature/spec.md`. Todos os exemplos usam **dados exclusivamente sintéticos**.

---

## 1. Visão do Produto

**Jardim de Tarefas (`gamified-to-do`)** é uma aplicação web de lista de tarefas gamificada com foco em **gamificação saudável** e estética acolhedora (direção visual e temática voltada ao público feminino, **sem** coletar gênero como campo de banco de dados).

Em vez de punir atrasos ou quebrar sequências (*streaks*), cada subtarefa, tarefa e lista concluída alimenta o crescimento visível de um **jardim digital 2D** e de uma **personagem personalizável 2D**, transformando produtividade cotidiana em progresso tangível, feedback positivo e autocuidado equilibrado.

---

## 2. Problema e Proposta de Valor

- **Problema:** listas de tarefas tradicionais são frias e muitos apps gamificados recorrem a mecânicas punitivas (perda de vida, *streaks* quebrados) que geram culpa e abandono.
- **Proposta de valor:**
  - Progresso exclusivamente aditivo (nenhuma perda de XP, moedas, medalhas ou plantas por inatividade ou exclusão).
  - Recompensas simbólicas (sementes, aceleradores, cosméticos 2D e frases vitoriosas) + recompensas reais de autocuidado (**Loja de Dopamina**).
  - Backend centralizador (*server-authoritative*) que garante consistência econômica, histórico auditável e proteção de dados pessoais desde o primeiro dia (LGPD).

---

## 3. Público-Alvo e Personas Sintéticas

- **Público-alvo:** pessoas **maiores de 18 anos** (autodeclarado no cadastro) que desejam organizar rotina doméstica, acadêmica, compras e autocuidado de forma leve e visual.
- **Persona sintética A — "Marina Exemplo" (24 anos, estudante):** organiza listas de atividades acadêmicas em subtarefas curtas e quer ver progresso rápido com frases de incentivo.
- **Persona sintética B — "Helena Sintética" (31 anos, profissional autônoma):** usa listas de afazeres domésticos e compras; valoriza planejar pausas reais na Loja de Dopamina sem culpa.

---

## 4. Conceito Central e Loop de Gamificação

```mermaid
flowchart LR
    A["Criar listas, tarefas e subtarefas"] --> B["Concluir subtarefa"]
    B --> C["Ganhar XP e moedas (calculados no servidor)"]
    B --> D{"Multiplo de 3 subtarefas na tarefa?"}
    D -->|"Sim"| E["+1 medalha de recompensa"]
    C --> F{"Lista inteira concluida?"}
    F -->|"Sim (1x)"| G["+1 medalha bonus"]
    C --> H["Subir nivel estatico (Iniciante -> Lenda)"]
    C --> I["Loja de Roupas e Loja de Sementes"]
    I --> J["Personalizar avatar 2D e plantar jardim SVG"]
    J --> K["Plantas crescem e exibem frases vitoriosas"]
    E --> L["Loja de Dopamina (recompensas fixas ou customizadas)"]
    G --> L
```

### Princípios de Produto (Gamificação Saudável)
- **Zero punição:** excluir lista, tarefa ou subtarefa **não** remove XP, moedas ou medalhas já ganhos (`soft-delete`).
- **Frases vitoriosas:** toda planta exibe uma frase de incentivo própria (ex.: *"Você conseguiu!"*, *"Foi difícil, mas você venceu!"*, *"Tarda, mas não falha!"*, *"Você deu seu melhor!"*).
- **Níveis de XP estáticos:** `Iniciante` → `Aprendiz` → `Disciplinado` → `Veterano` → `Campeão` → `Mestre` → `Lenda` (limiares definidos no [ADR-0003](./adr/0003-regras-xp-moedas-medalhas-e-niveis.md)).
- **Loja de Dopamina consciente:** catálogo pré-preenchido com foco em autocuidado; recompensas não alimentares (ex.: *"2h de descanso"*, *"ficar sem fazer nada"*, *"ir ao cinema"*, *"um dia de spa"*) têm destaque visual e custo inicial menor ou igual às alimentares (ex.: *"um sorvete merecido"*, *"fatia generosa do bolo favorito"*, *"comer num rodízio"*). A usuária pode incluir, editar ou excluir recompensas e ajustar preços na gestão do seu próprio catálogo, mantendo o resgate 100% *server-authoritative* (ver [ADR-0003](./adr/0003-regras-xp-moedas-medalhas-e-niveis.md)).

---

## 5. Entidades Conceituais

> Nomes técnicos em inglês (Princípio I); esquema SQL detalhado pertence às migrations Flyway de cada spec.

| Entidade Conceitual | Responsabilidade | Módulo Proprietário |
| --- | --- | --- |
| `UserAccount` | Conta autenticada (e-mail, hash de senha, apelido opcional, confirmação 18+, aceite versionado de Termos/Política) | `identity` |
| `VerificationToken` / `RefreshSession` | Verificação de e-mail, redefinição de senha e sessão refresh rotativa | `identity` |
| `ConsentRecord` | Registro auditável de finalidade, base legal e versão de Termos/Política aceita (e revogação de opcionais) | `identity` |
| `TaskList` | Lista nomeável pela usuária (ex.: compras, atividades acadêmicas, afazeres domésticos) | `tasks` |
| `Task` | Atividade dentro de uma lista, com categoria/tipo e faixa de esforço estimada | `tasks` |
| `Subtask` | Etapa executável de uma tarefa; sua conclusão gera XP, moedas e avança o contador de medalhas | `tasks` |
| `WalletProfile` & `WalletTransaction` | Saldo atual de XP/moedas/medalhas, nível atual e ledger imutável de créditos/débitos | `gamification` |
| `MedalTransaction` & `LevelHistory` | Ledger imutável de ganho/uso de medalhas e histórico de promoções de nível | `gamification` |
| `SeedCatalogItem` & `UserInventoryItem` | Catálogo de sementes/aceleradores e inventário da usuária | `garden` |
| `GardenPlot` | Slot do jardim contendo planta, `planted_at`, aceleração aplicada e frase vitoriosa | `garden` |
| `AvatarCosmeticCatalog` & `AvatarProfile` | Itens 2D (pele, cabelo, maquiagem, roupas, acessórios), itens desbloqueados e estado visual JSON | `avatar` |
| `ShopOrder` | Histórico auditável e idempotente de compras (roupas/sementes/aceleradores) | `shop` |
| `DopamineReward` & `DopamineRedemption` | Catálogo próprio da usuária (semeado no onboarding) e histórico de resgates com medalhas | `shop` |

---

## 6. Escopo do MVP vs Pós-MVP

### Dentro do MVP (Specs `001` a `008`)
1. Plataforma web em nuvem (*free tier*): frontend estático como **Cloudflare Workers Static Assets**, backend Docker no **Render Free**, banco PostgreSQL no **Neon Free** e envio transacional via **Resend Free**.
2. Autenticação completa: cadastro (18+, e-mail/senha/apelido opcional, aceite versionado), verificação de e-mail, login, refresh rotativo cross-origin, logout, recuperação de senha por e-mail e endpoints LGPD (exportar JSON, editar dados, revogar consentimento opcional, **exclusão irreversível em cascata**).
3. Listas, tarefas e subtarefas com exclusão sem punição e histórico de concluídas (sem desmarcar tarefa/subtarefa concluída no MVP).
4. Motor de gamificação atômico e idempotente: XP/moedas por categoria + esforço estimado, medalhas `floor(n/3)` por tarefa + 1 bônus ao concluir a lista inteira, 7 níveis estáticos e ledgers imutáveis.
5. Jardim 2D SVG em camadas com sementes iniciais gratuitas, crescimento por tempo decorrido no servidor (`planted_at`), aceleradores e frase vitoriosa própria por planta.
6. Personagem 2D SVG em camadas (pele, cabelo, maquiagem, acessórios, roupa) com itens iniciais gratuitos e falas/poses determinísticas contextuais (sem LLM em runtime).
7. Três lojas: **Loja de Roupas** (moedas), **Loja de Sementes & Aceleradores** (moedas) e **Loja de Dopamina** (medalhas, catálogo pré-preenchido editável pela usuária).
8. Documentação viva (`README.md`, Swagger/OpenAPI PT-BR, runbooks LGPD) e CI verde (`ci.yml`) com PostgreSQL real.

### Fora do MVP (Pós-MVP / Backlog Futuro)
- Regras **dinâmicas** de nível de XP (exigiria novo ADR substituindo o [ADR-0003](./adr/0003-regras-xp-moedas-medalhas-e-niveis.md)).
- Reabertura/desmarcar tarefas ou subtarefas concluídas.
- Cronômetro de foco em tempo real (sessão *Pomodoro* server-side).
- Efeitos sonoros, temas sazonais do jardim, compartilhamento social de jardim.
- Atendimento a menores de 18 anos (exigiria revisão jurídica completa do art. 14 da LGPD).
- Autenticação social (OAuth Google/Apple) e notificações push/lembretes por e-mail recorrentes.

---

## 7. Fases de Entrega (Specs Verticais)

| Ordem | Spec | Entrega Independente |
| --- | --- | --- |
| `001` | `specs/001-platform-bootstrap` | Monorepo `backend/` + `frontend/`, branch `main`, Spring Boot 4.2 + Modulith 2.2 (6 módulos + teste arquitetural), Flyway, `/api/v1/health`, `ProblemDetail`, Swagger/OpenAPI, Dockerfile 512 MB, UI com *cold start*, CI com PostgreSQL |
| `002` | `specs/002-identity-auth-lgpd` | Auth (JWT + refresh cross-origin), verificação/reset via Resend Free, consentimento 18+/Termos, endpoints LGPD (art. 18 + *hard delete* em cascata), rate limiting |
| `003` | `specs/003-task-lists-and-tasks` | CRUD de listas, tarefas e subtarefas, conclusão idempotente emitindo eventos de domínio, *soft-delete* sem punição, histórico |
| `004` | `specs/004-gamification-engine` | Cálculo server-authoritative de XP/moedas/medalhas, 7 níveis estáticos, ledgers imutáveis e painel de progresso/extrato |
| `005` | `specs/005-garden-and-plants` | Sementes iniciais gratuitas, plantio em slots JSON, crescimento por `planted_at`, aceleradores, frases vitoriosas e SVG em camadas |
| `006` | `specs/006-avatar-customization` | Personagem 2D SVG em camadas, itens base gratuitos, salvamento JSON e falas/poses contextuais |
| `007` | `specs/007-shops-and-dopamine` | Lojas de Roupas, Sementes/Aceleradores e Dopamina (pré-preenchida e editável), compras/resgates atômicos com `Idempotency-Key`, rate limiting e histórico |
| `008` | `specs/008-polish-e2e-and-deploy` | Hardening final, testes de concorrência/*cold start* E2E, revisão cruzada `README.md`/OpenAPI/LGPD e deploy Render + Neon + Cloudflare + Resend |

---

## 8. Critérios de Sucesso do MVP

- **Integridade econômica:** 0 ocorrências de saldo negativo, recompensa duplicada ou débito em dobro sob requisições repetidas ou concorrentes.
- **Isolamento multiusuária:** 100% das rotas privadas filtradas por `user_id` do JWT (0 vazamentos entre contas nos testes de integração).
- **Conformidade LGPD:** exclusão de conta apaga em cascata todos os dados vinculados à titular, mantendo apenas eventual log operacional de incidentes sem PII por 5 anos; zero PII real no repositório.
- **Resiliência *free tier*:** backend estável dentro de 512 MB RAM no Render Free e frontend exibindo feedback amigável durante *cold start* (~1 min).
- **Rastreabilidade SDD:** 100% dos fluxos do MVP cobertos por `AC-*` em specs aprovadas, testes automatizados verdes no `ci.yml`, `README.md` e Swagger/OpenAPI sincronizados.
