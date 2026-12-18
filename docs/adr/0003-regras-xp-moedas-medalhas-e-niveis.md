# ADR-0003 — Fórmulas de XP/Moedas, Gatilhos de Medalhas, Níveis Estáticos e Regras de Gamificação

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios I, II, III, V, IX

---

## Contexto

O sistema precisa recompensar conclusões de subtarefas, tarefas e listas com **XP**, **moedas do jogo** e **medalhas de recompensa**, manter **gamificação saudável** (sem punições) e garantir que **100% dos cálculos ocorram no backend**.

As definições abaixo consolidam as respostas aprovadas pela usuária e tornam os cálculos totalmente determinísticos e testáveis via TDD (`AC-*`).

---

## Decisão

### 1. Categorias de Tarefa e Faixas de Esforço Estimadas (sem punir demora)

Em vez de calcular `completed_at - created_at` (o que puniria quem retoma uma tarefa dias depois) ou confiar em tempo enviado livremente no momento da conclusão, cada tarefa recebe:
- **`task_category`** (slug EN / rótulo PT-BR):
  - `chore` (*Afazeres domésticos*) — multiplicador **1.0**
  - `shopping` (*Compras*) — multiplicador **0.9**
  - `study` (*Atividades acadêmicas*) — multiplicador **1.2**
  - `work` (*Trabalho / Projetos*) — multiplicador **1.2**
  - `self_care` (*Autocuidado / Saúde*) — multiplicador **1.1**
  - `other` (*Outro*) — multiplicador **1.0**
- **`effort_band`** (faixa de esforço estimada na criação/edição da tarefa, **antes** de concluir):
  - `quick` (*Rápida: 5–15 min*) — base por subtarefa: **10 XP / 5 moedas**
  - `medium` (*Média: 15–45 min*) — base por subtarefa: **20 XP / 10 moedas**
  - `long` (*Longa: 45+ min*) — base por subtarefa: **35 XP / 18 moedas**

> Alterar `task_category` ou `effort_band` **após** a tarefa já ter subtarefa concluída é bloqueado (ou não afeta retroativamente subtarefas já pagas), evitando manipulação do cálculo.

### 2. Fórmula de XP e Moedas

Todas as contas usam aritmética inteira com arredondamento `HALF_UP` (em `BigDecimal` → `int`):

1. **Conclusão de subtarefa:**
   - `xp_subtask = round(base_xp(effort_band) * category_multiplier(task_category))`
   - `coins_subtask = round(base_coins(effort_band) * category_multiplier(task_category))`
   - **Exemplo sintético:** tarefa `study` (`1.2`) + `medium` (`20 XP / 10 moedas`) → cada subtarefa concede **`24 XP` e `12 moedas`**.

2. **Conclusão de tarefa inteira** (disparada automaticamente quando todas as subtarefas ativas não excluídas da tarefa estão `COMPLETED`, e a tarefa possui ≥ 1 subtarefa concluída; se uma tarefa for criada sem subtarefas, conclui diretamente com `1` unidade base equivalente):
   - Bônus de fechamento de tarefa (uma única vez por tarefa, flag `task_bonus_awarded`):
   - `xp_task_bonus = round(base_xp(effort_band) * 0.5)`
   - `coins_task_bonus = round(base_coins(effort_band) * 0.5)`
   - **Exemplo sintético:** tarefa `study` + `medium` com 3 subtarefas → `3 × (24 XP / 12 moedas)` + bônus `(10 XP / 5 moedas)` = **`82 XP` e `41 moedas`**.

3. **Conclusão de lista inteira** (disparada automaticamente quando todas as tarefas ativas não excluídas da lista estão `COMPLETED`, e a lista possui ≥ 1 tarefa concluída; uma única vez por lista, flag `list_bonus_awarded`):
   - `xp_list_bonus = 50`
   - `coins_list_bonus = 25`
   - **`+1 medalha bônus`** (ver seção 3).

> *Nota anti-farming:* uma lista concluída que já recebeu `list_bonus_awarded = true` não paga novo bônus se novas tarefas forem adicionadas depois (a usuária pode criar uma nova lista). Uma tarefa que já recebeu `task_bonus_awarded = true` não paga novo bônus ao receber novas subtarefas; porém, novas subtarefas concluídas continuam pagando XP/moedas normais e avançando o contador de medalhas `floor(n/3)`.

### 3. Gatilho Definitivo de Medalhas

Regra aprovada: **`floor(n / 3)` subtarefas concluídas na tarefa + 1 medalha bônus ao concluir a lista inteira**.

Para impedir duplicidade ou perda ao adicionar subtarefas progressivamente:
- Cada tarefa mantém `medals_awarded_count INT NOT NULL DEFAULT 0`.
- Quando uma subtarefa da tarefa passa para `COMPLETED`, o servidor calcula:
  - `completed_count` = total de subtarefas da tarefa com `status = 'COMPLETED'` (incluindo *soft-deleted* que já foram concluídas, preservando justiça sem punição).
  - `eligible_medals = floor(completed_count / 3)`
  - `delta = eligible_medals - medals_awarded_count`
  - Se `delta > 0`: credita `delta` medalha(s) em `gamification_wallets` + `gamification_medal_transactions` (`reason = 'SUBTASK_TRIO_MILESTONE'`) e incrementa `medals_awarded_count`.
- **Exemplos:**
  - Tarefa com 2 subtarefas concluídas → `0` medalhas pela tarefa.
  - Tarefa com 3 subtarefas concluídas → `1` medalha (`floor(3/3) = 1`).
  - Tarefa com 6 subtarefas concluídas → `2` medalhas (`floor(6/3) = 2`).
  - Ao concluir **todas** as tarefas ativas de uma lista (≥ 1 tarefa concluída) → **`+1` medalha bônus** (`reason = 'LIST_COMPLETED_BONUS'`, `list_bonus_awarded = true`).

### 4. Tabela Estática dos 7 Níveis de XP

Conforme Princípio IX, os limiares são **estáticos** no backend (mudar para cálculo dinâmico exige novo ADR):

| Ordem | Slug (`backend/API/SQL`) | Rótulo (`PT-BR / UI / Swagger`) | XP Mínimo Acumulado |
| --- | --- | --- | --- |
| 1 | `beginner` | Iniciante | `0` |
| 2 | `apprentice` | Aprendiz | `200` |
| 3 | `disciplined` | Disciplinado | `600` |
| 4 | `veteran` | Veterano | `1.300` |
| 5 | `champion` | Campeão | `2.500` |
| 6 | `master` | Mestre | `4.500` |
| 7 | `legend` | Lenda | `8.000` |

- Ao cruzar um limiar, o servidor atualiza `current_level` e grava registro imutável em `gamification_level_history`.
- **Proibição de regressão:** nível nunca diminui por inatividade ou exclusão de tarefa.

### 5. Exclusão e Reabertura (Sem Punição)

- **Exclusão (`soft-delete`):** excluir lista, tarefa ou subtarefa marca `deleted_at = now` e oculta o item das listagens ativas. **Nenhum XP, moeda ou medalha já ganho é estornado.**
- **Reabertura / desmarcar concluída:** **bloqueado no MVP** (`409 Conflict`). Após concluir uma subtarefa/tarefa, o estado `COMPLETED` é terminal no MVP, impedindo *farming* e simplificando a auditoria do ledger.
- **Exclusão de tarefa pendente:** se uma lista tinha 2 tarefas (1 concluída, 1 pendente) e a usuária excluir a pendente, a lista só dispara o bônus de conclusão quando houver pelo menos 1 tarefa concluída e nenhuma pendente — o backend reavalia a conclusão da lista **na mesma transação** do *soft-delete* se desejado na spec `003` (documentar com clareza nos `AC-*` de `003`/`004`).

### 6. Crescimento das Plantas e Aceleradores

- **Baseado em tempo decorrido no servidor** (`planted_at` UTC), **zero cron/polling** necessário no Render Free / Neon Free:
  - `effective_elapsed_seconds = (now - planted_at) + accelerated_seconds`
  - `progress = clamp(effective_elapsed_seconds / growth_duration_seconds, 0.0, 1.0)`
- **Estágios calculados na leitura:**
  - `0%` a `< 33%`: `seed` (*Semente*)
  - `33%` a `< 66%`: `sprout` (*Broto*)
  - `66%` a `< 100%`: `budding` (*Crescendo*)
  - `100%`: `bloomed` (*Florida / Completa*)
- **Aceleradores:** comprados na Loja de Sementes; ao aplicar um acelerador numa planta não florida, o backend soma `boost_seconds` a `accelerated_seconds` atomicamente (`@Transactional`) e consome 1 unidade do inventário. Plantas já `bloomed` rejeitam acelerador (`409 Conflict`).
- **Frases vitoriosas:** toda espécie de planta possui frase própria cadastrada no catálogo (exibida em destaque ao florescer e sempre acessível ao selecionar a planta no jardim).

### 7. Loja de Dopamina — Catálogo Pré-preenchido e Customizável

Por decisão aprovada da usuária, cada conta recebe no onboarding um **catálogo inicial pré-preenchido** (editável por ela — incluir, editar preço/título e excluir), com as seguintes regras:

- **Recompensas padrão pré-preenchidas (respeitando rigorosamente Princípio IX — `não alimentar ≤ alimentar`):**
  - *Não alimentares (destaque visual no topo):*
    - `"2h de descanso"` (`non_food`) — **1 medalha**
    - `"Ficar sem fazer nada"` (`non_food`) — **1 medalha**
    - `"Ir ao cinema"` (`non_food`) — **2 medalhas**
    - `"Um dia de spa"` (`non_food`) — **3 medalhas**
  - *Alimentares:*
    - `"Um sorvete merecido"` (`food`) — **2 medalhas**
    - `"Uma fatia generosa do bolo favorito"` (`food`) — **2 medalhas**
    - `"Comer num rodízio"` (`food`) — **4 medalhas**
- **Resgate *server-authoritative*:** ao resgatar (`POST /api/v1/shop/dopamine-rewards/{rewardId}/redeem`), o frontend envia **apenas** `rewardId` + `Idempotency-Key` (nunca o custo). O servidor consulta `medal_cost` na linha pertencente à usuária autenticada e debita atomicamente.
- **Gestão customizada + Gamificação Saudável:** ao incluir/editar uma recompensa, o backend valida `category IN ('non_food', 'food')`, `medal_cost BETWEEN 1 AND 100` e `title` não vazio (≤ 120 chars). Caso a usuária defina um item `non_food` mais caro que um item `food`, a API retorna **aviso educativo** no frontend (ex.: *"Dica de gamificação saudável: destaque opções não alimentares acessíveis"*) — mantendo autonomia da usuária sem comprometer os valores padrão do sistema. *(Se desejar bloqueio rígido no servidor, registrar ajuste antes da spec `007`.)*
- **Resgates ilimitados:** enquanto houver medalhas suficientes, uma mesma recompensa ativa pode ser resgatada quantas vezes a usuária quiser, gravando cada ocorrência no histórico (`shop_dopamine_redemptions`).

---

## Alternativas Descartadas

- **Tempo real `completed_at - created_at`:** pune pausas normais e incentiva criar tarefas apenas quando já estão prontas (contra Princípio IX).
- **Níveis dinâmicos por frequência:** explicitamente vedado no MVP pelo Princípio IX (gera ansiedade/regressão); exige novo ADR caso seja considerado no futuro.
- **Crescimento das plantas por cron job:** desperdício de *CU-hours* no Neon Free (impediria *scale-to-zero* em 5 min) e frágil no Render Free.

---

## Consequências

- **Positivas:** regras 100% determinísticas, auditáveis, imunes a *client tampering* e fáceis de cobrir com TDD (`AC-*`).
- **Riscos / Atenções:** calibrar preços das lojas (roupas e sementes) na `specs/007-shops-and-dopamine` para que uma usuária nova consiga comprar a primeira semente/item cosmético em 1–2 tarefas médias (sensação de recompensa rápida).
