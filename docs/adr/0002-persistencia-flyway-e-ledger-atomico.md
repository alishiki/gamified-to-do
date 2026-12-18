# ADR-0002 — Persistência JDBC, Migrações Flyway, Atomicidade, Idempotência e Hard Delete

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios IV, V, VI, VII, VIII

---

## Contexto

O backend rodará no **Render Free** (0.1 CPU / 512 MB RAM) conectado ao **Neon Free** (PostgreSQL serverless com *scale-to-zero* em 5 min, 1 GB de armazenamento e janela de *Instant Restore* de 6 horas).

Os fluxos centrais envolvem operações financeiras internas (crédito de XP/moedas/medalhas, compra de sementes/cosméticos e resgate de recompensas na Loja de Dopamina), que exigem **atomicidade**, **idempotência** e **proibição absoluta de saldo negativo**, além de **exclusão irreversível em cascata (LGPD)**.

---

## Decisão

1. **Acesso a dados:** **`NamedParameterJdbcTemplate` (Spring JDBC)** em vez de JPA/Hibernate.
   - **Justificativa:** menor consumo de heap/metaspace em 512 MB RAM, *cold start* mais rápido em 0.1 CPU, ausência de *lazy-loading* acidental ou N+1 oculto, e controle explícito de SQL para:
     - filtros obrigatórios `WHERE user_id = :userId` (anti-IDOR),
     - débitos condicionais atômicos (`UPDATE ... SET coin_balance = coin_balance - :cost WHERE user_id = :userId AND coin_balance >= :cost`),
     - cláusulas `ON DELETE CASCADE` e constraints `CHECK`.
   - **Mapeamento:** uso de Java `record`s imutáveis + `RowMapper`s explícitos por módulo.

2. **Schema e migrações (`Flyway`):**
   - Toda mudança de schema ocorre exclusivamente via arquivos imutáveis `backend/src/main/resources/db/migration/V{NNNN}__{module}_{description}.sql`.
   - Proibido editar migration já aplicada ou alterar schema manualmente em produção.
   - Convenções SQL (em inglês):
     - Chaves primárias: `UUID` (geradas na aplicação com UUIDv4/v7 aleatório não previsível para reduzir risco de enumeração).
     - Datas/horas: `TIMESTAMPTZ` sempre em UTC.
     - Valores econômicos: `INTEGER`/`BIGINT` (nunca `FLOAT`/`DOUBLE`) com `CHECK (coin_balance >= 0)`, `CHECK (xp_total >= 0)`, `CHECK (medal_balance >= 0)`.
     - Nomes de tabelas prefixados pelo domínio quando ajudar a clareza de propriedade modular (ex.: `identity_users`, `tasks_lists`, `gamification_wallets`, `garden_plots`, `avatar_profiles`, `shop_orders`, `shop_dopamine_rewards`).
     - Toda tabela vinculada à titular possui `user_id UUID NOT NULL REFERENCES identity_users(id) ON DELETE CASCADE` (ou cadeia equivalente via FK com `ON DELETE CASCADE`), garantindo consistência referencial e *hard delete* completo.

3. **Transações e prevenção de condições de corrida:**
   - Conclusão de subtarefa/tarefa/lista, crédito de XP/moedas/medalhas, compra, acelerador, plantio e resgate rodam dentro de **`@Transactional`**.
   - **Transição única de estado em conclusões:**
     ```sql
     UPDATE tasks_subtasks
        SET status = 'COMPLETED',
            completed_at = :now
      WHERE id = :subtaskId
        AND user_id = :userId
        AND status = 'PENDING';
     ```
     Apenas a requisição que atualizar `1` linha dispara o crédito de recompensas. Chamadas repetidas ou concorrentes retornam `0` linhas e respondem de forma idempotente (sem duplicar XP/moedas/medalhas).
   - **Débito condicional de moedas e medalhas:**
     ```sql
     UPDATE gamification_wallets
        SET coin_balance = coin_balance - :amount,
            updated_at = :now
      WHERE user_id = :userId
        AND coin_balance >= :amount;
     ```
     Zero linhas atualizadas significa saldo insuficiente → `409 Conflict` (`ProblemDetail`), sem jamais permitir saldo negativo mesmo sob concorrência paralela.

4. **Idempotência de compras e resgates (`Idempotency-Key`):**
   - Endpoints mutáveis de compra (`shop`) e resgate exigem cabeçalho `Idempotency-Key` (string opaca ≤ 128 chars, escopada por `(user_id, endpoint, idempotency_key)` em tabela `shop_idempotency_keys` com FK `ON DELETE CASCADE`).
   - Primeira chamada executa a operação e persiste `status_code` + `response_body` JSON na **mesma transação**.
   - Reenvio da mesma chave pela mesma usuária retorna a resposta armazenada sem debitar novamente; reuso da mesma chave com *payload hash* diferente retorna `422 Unprocessable Entity` (`ProblemDetail`).

5. **Ledgers imutáveis (enquanto a conta existir):**
   - Tabelas `gamification_wallet_transactions` (créditos/débitos de XP e moedas), `gamification_medal_transactions` (ganho/uso de medalhas) e `gamification_level_history` são **append-only** (nunca sofrem `UPDATE` nem `DELETE` por fluxos de negócio).
   - Exceção única: **exclusão irreversível de conta LGPD**, conforme [ADR-0004](./0004-autenticacao-seguranca-e-lgpd.md), que executa `DELETE FROM identity_users WHERE id = :userId` e remove em cascata todos os registros vinculados à usuária (incluindo ledgers e chaves de idempotência).

6. **Pool HikariCP e resiliência ao *scale-to-zero* do Neon Free:**
   - `maximum-pool-size: 4` (mantido dentro da faixa 3–5 do Princípio IV).
   - `minimum-idle: 1` (alinhado ao [ADR-0005](./0005-stack-dependencias-e-free-tier.md); eventual ajuste para `0` para economizar *CU-hours* no Neon quando ocioso fica sujeito a revisão em `008-polish-e2e-and-deploy`).
   - `connection-timeout: 15000` (15 s) para tolerar reativação de compute do Neon sem erro 500 imediato.
   - `sslmode=require` obrigatório em produção.

---

## Alternativas Descartadas

- **Spring Data JPA / Hibernate:** maior consumo de RAM e tempo de inicialização em 512 MB / 0.1 CPU; abstração excessiva para queries SQL com `UPDATE ... WHERE` condicional e ledgers append-only.
- **Controle de concorrência apenas em código Java (`synchronized`):** falha com múltiplas requisições simultâneas sobre estado do banco e não garante integridade no PostgreSQL.
- **Anonimização parcial mantendo ledgers órfãos:** descartada por decisão explícita da usuária (LGPD), que optou por **`ON DELETE CASCADE` completo** sem histórico individualizado após exclusão da conta.

---

## Consequências

- **Positivas:** uso mínimo de memória, desempenho previsível, proteção estrutural contra saldo negativo/duplicidade e conformidade simples e auditável com exclusão LGPD em cascata.
- **Custos / Atenções:** exige escrita disciplinada de SQL e `RowMapper`s e testes de integração obrigatórios contra PostgreSQL real no `ci.yml` (Princípio VIII).
- **Nota de compatibilidade com Spring Modulith 2.2 (atualizada em `2026-12-18`, spec `001`):** a tabela técnica `event_publication` é criada explicitamente via migração Flyway (`V0001__platform_event_publication.sql`, conferindo na implementação o DDL exato esperado pelo `spring-modulith-starter-jdbc` `2.2.0`), com `spring.modulith.events.jdbc.schema-initialization.enabled=false` (Princípio V). Nenhum dado pessoal sensível (como título de tarefa ou e-mail) deve ser serializado em payloads de eventos persistidos — enviar apenas IDs (`userId`, `taskId`, `subtaskId`, `listId`) e atributos de domínio (`category`, `effortBand`), ou limpar publicações vinculadas na exclusão LGPD.
