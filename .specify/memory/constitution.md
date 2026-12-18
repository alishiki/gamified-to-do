# gamified-to-do (Jardim de Tarefas) — Constitution

## Princípios (NON-NEGOTIABLE)

### I. Idioma
- **Inglês:** código-fonte, classes, funções/métodos, variáveis, endpoints, tabelas/colunas e testes.
- **Português:** documentação (PRD, specs, ADRs), critérios `AC-*`, comentários, erros, exceções e textos de UI.

### II. Spec-Driven Development & Rastreabilidade
- Nenhuma implementação sem Spec aprovada (`specs/NNN-feature/spec.md`) com critérios `AC-001`, `AC-002`, etc.
- Fórmulas de XP/dinheiro, gatilhos de medalhas e decisões arquiteturais exigem ADR (`docs/adr/000X-titulo.md`).
- Proibido criar endpoints, tabelas, moedas ou regras fora da Spec ou Tasks.
- Atualize o REDME.md da Spec com links para ADRs, testes e tarefas relacionadas.

### III. Backend Centralizador & Frontend Fino
- **Backend:** fonte única da verdade (regras, cálculos, validações, saldo, transações e persistência).
- **Frontend:** apenas apresentação via REST/HTTP, estado visual local e assets estáticos. Zero cálculo econômico ou acesso direto ao banco no cliente.

### IV. Atomicidade, Idempotência e Histórico
- Toda conclusão (subtarefa, tarefa, lista), crédito de XP/moedas/medalhas, compra (roupas/sementes), acelerador, plantio ou resgate exige **transação atômica**.
- Operações repetidas não podem duplicar recompensas, debitar em dobro nem gerar saldo negativo.
- Persistir histórico de conclusões, ganhos, mudanças de nível, compras, plantas e resgates.

### V. Testes & Critérios de Aceite (`AC-*`)
- **TDD obrigatório** para domínio e gamificação: escrever teste falhando a partir do `AC-*` → código mínimo → refatorar. Todo teste referencia seu `AC-*` no nome ou em comentário curto.
- **Integração obrigatória:** contratos HTTP/erros padronizados, CRUD e persistência atômica, e *edge cases* (duplicidade, saldo/medalhas insuficientes, concorrência e transição subtarefa → tarefa → lista).

### VI. Gamificação Saudável
- Sem *streaks* punitivos nem perda de XP, moedas, medalhas ou plantas por inatividade.
- Toda planta exibe frase vitoriosa própria.
- Na Lojinha de Dopamina, recompensas não alimentares têm destaque visual e custo igual ou inferior às alimentares.
- Limiares de nível de XP são **estáticos** no backend; regras dinâmicas exigem ADR.

### VII. Simplicidade, Free-Tier, Segurança e Observabilidade
- **YAGNI e assets leves:** priorizar recursos nativos e respeitar as fases do MVP; personagem 2D e jardim em camadas SVG modulares controladas por JSON no banco, servidas como estáticos pelo frontend (sem engines pesadas nem *egress* extra do banco).
- **Free-tier:** manter consumo compatível com memória gratuita (ex.: 512 MB RAM) e tratar *cold start* da API amigavelmente na UI.
- **Segurança:** segredos apenas em variáveis de ambiente (nunca em código, commits ou logs); autenticação/autorização por usuária em endpoints privados; CORS restrito à origem do frontend.
- **Observabilidade:** logs claros e estruturados para fluxos críticos e erros, sem expor dados sensíveis.

### VIII. Dependências e Versões Travadas
- Proibido adicionar, importar, substituir, atualizar ou remover qualquer dependência ou versão explícita nos manifestos sem **aprovação prévia da usuária** em Spec, `plan.md` ou ADR.
- Toda proposta exige: justificativa técnica, alternativas nativas/mais leves, impacto (bundle/imagem, memória/*free-tier*, compatibilidade, licença, segurança) e versão exata fixada.

## Referências (não duplicar aqui)
- **Produto, entidades e fases do MVP:** `docs/prd.md`
- **Stack, banco, deploy:** ``
- **fórmulas, cálculos e regra de negócios:** `docs/adr/`
- **Fluxo de agentes, economia de contexto e comandos:** `AGENTS.md`

## Execução & Definição de Pronto (DoD)
- **Ambiguidade:** parar e perguntar antes de assumir regra de negócio, alterar contrato ou adicionar dependência.
- **DoD:** build sem erros, testes `AC-*` verdes e restrições de segurança/*free-tier* preservadas.

## Governance
- Esta constituição prevalece sobre sugestões ad-hoc de agentes.
- Mudanças seguem **SemVer** (`MAJOR` incompatível, `MINOR` novo princípio/seção, `PATCH` ajuste textual) e atualizam `Last Amended`.

**Version**: 1.0.0 | **Ratified**: 2026-12-17 | **Last Amended**: 2026-12-17