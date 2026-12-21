<!--
Sync Impact Report
Version change: 1.3.0 -> 1.4.0
Modified principles: none
Added principles: XIV. Mentoria Didática e Aprendizagem
Removed sections: none
Follow-up TODOs: none
-->

# gamified-to-do (Jardim de Tarefas) — Constitution

## Princípios (NON-NEGOTIABLE)

### I. Idioma e Nomenclatura
- **Inglês:** código-fonte, classes, funções/métodos, variáveis, pacotes, rotas REST (`/api/v1/...`), schemas JSON, tabelas/colunas SQL e testes.
- **Português (BR):** documentação (`README.md`, PRD, specs, ADRs e descrições do Swagger/OpenAPI), critérios `AC-*`, comentários, erros, exceções e textos de UI.
- **Artefatos SDD:** títulos, orientações, narrativas, critérios e descrições em `spec.md`, `plan.md`, `research.md`, `data-model.md`, `tasks.md`, `quickstart.md`, checklists e contratos devem estar em Português (BR). Identificadores técnicos, nomes de arquivos, código, comandos, chaves/campos de API e SQL permanecem em inglês; esta regra não traduz nem altera o código.
- O identificador do repositório e do projeto é `gamified-to-do`.

### II. Spec-Driven Development & Rastreabilidade
- **Fluxo oficial:** planejamento e refinamento no **Gemini/Antigravity**; implementação no **IntelliJ IDEA** via **GitHub Copilot** com **GitHub Spec Kit**.
- Nenhuma implementação sem spec aprovada (`specs/NNN-feature/spec.md`) com critérios `AC-001`, `AC-002`, etc.
- Fórmulas de XP/dinheiro, gatilhos de medalhas e decisões arquiteturais exigem ADR imutável (`docs/adr/000X-titulo.md`); mudanças exigem novo ADR substituindo o anterior.
- Proibido criar endpoints, tabelas, moedas ou regras fora da spec ou das tasks.

### III. Arquitetura Modular & Backend Centralizador
- **Monólito Modular** (validável com **Spring Modulith 2.2.x**): um único deploy e um único banco, com fronteiras rígidas nos módulos `identity`, `tasks`, `gamification`, `garden`, `avatar` e `shop`.
- Comunicação entre módulos ocorre apenas via interfaces públicas ou eventos de domínio; acesso direto a tabelas ou repositórios de outro módulo é proibido.
- **Server-authoritative:** o backend é a fonte única da verdade (regras, cálculos, validações, saldo, transações e persistência). O frontend é fino: exibe estado via REST/HTTP, envia apenas intenções (nunca XP, preço, moeda ou medalha) e mantém assets estáticos e estado visual local. Zero cálculo econômico ou acesso direto ao banco no cliente.

### IV. Stack, Versões Travadas e Infraestrutura Free-Tier
- **Backend:** **Java 25 (Zulu)**, **Apache Maven 3.9.16**, **Spring Boot 4.2.x**, **Spring Security 7.2.x**, **Spring Modulith 2.2.x**, **`NamedParameterJdbcTemplate` (ou JPA)** e **Flyway**, empacotados em Docker no **Render Free** (0.1 CPU / 512 MB RAM, 750h/mês).
- **Banco de dados:** **PostgreSQL no Neon Free** (1 GB, 100 CU-hours/mês, 5 GB egress, 10 branches, *scale-to-zero* em 5 min).
- **Frontend:** **React + TypeScript + Vite** hospedado como *Static Assets* no **Cloudflare Workers**, com build/deploy via Wrangler e previews por branch. Requisições de assets estáticos são gratuitas e ilimitadas; qualquer lógica dinâmica futura no Worker deve respeitar os limites do plano contratado.
- **Assets 2D:** **SVGs modulares em camadas** controladas por JSON no banco, servidos como estáticos pelo frontend (sem engines pesadas nem *egress* extra do banco).
- **CI/CD:** **GitHub Actions** (`ci.yml`) valida PRs e pushes em `main`; **Cloudflare Workers Builds** publica o frontend em `main` e cria previews de branches.
- **Limites operacionais:** manter a JVM ajustada para 512 MB RAM (ex.: `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC`), pool HikariCP enxuto (3–5 conexões) e tratamento amigável de *cold start* (~1 min) na UI.
- Nenhuma versão explícita de linguagem, build tool ou runtime deve ser removida ou alterada no `pom.xml`, `package.json`, `Dockerfile` ou CI sem ADR aprovado.

### V. Atomicidade, Idempotência e Histórico Auditável
- Toda alteração de schema ocorre exclusivamente via migrações **Flyway** imutáveis (proibida edição manual em produção).
- Toda conclusão (subtarefa, tarefa, lista), crédito de XP/moedas/medalhas, compra (roupas/sementes), acelerador, plantio ou resgate exige **transação atômica** (`@Transactional`).
- Operações repetidas devem ser **idempotentes** (transição única de estado ou `Idempotency-Key`), impedindo recompensas duplicadas ou débito em dobro.
- **Ledger imutável:** persistir histórico auditável de conclusões, ganhos/gastos (`wallet_transactions`, `medal_transactions`), mudanças de nível, compras, plantas e resgates. Saldo negativo é proibido via restrições no banco e queries condicionais.
- Quando houver exclusão de conta (LGPD), os identificadores pessoais devem ser eliminados ou anonimizados de forma irreversível, mantendo a consistência referencial sem permitir reidentificação.

### VI. Segurança e Observabilidade
- **Autenticação:** senhas com `Argon2` ou `BCrypt`; *access token* JWT de curta duração (15 min) em memória e *refresh token* rotativo em cookie `HttpOnly; Secure; SameSite=None` (cross-origin `workers.dev` ou domínio próprio ↔ `onrender.com`).
- **Autorização *ownership-scoped*:** todo acesso a dados privados filtra pelo `user_id` extraído do token autenticado — nunca de parâmetros enviados pelo cliente (anti-IDOR).
- **Borda e validação:** CORS restrito à origem exata do frontend, validação obrigatória (`@Valid`) em DTOs, erros padronizados via `ProblemDetail` (RFC 9457) sem *stack traces* e *rate limiting* em auth/compras.
- **Segredos e logs:** segredos apenas em variáveis de ambiente (nunca em código, commits ou logs); logs claros e estruturados para fluxos críticos e erros, sem expor dados sensíveis nem pessoais (PII).

### VII. Privacidade e Conformidade com a LGPD (Lei nº 13.709/2018)
- **Uso seguro de IA no SDD:** proibido inserir dados pessoais reais (e-mail, nome civil real, CPF, senhas, tokens, dumps de banco ou logs de produção) em prompts de IA, specs, ADRs, commits, issues, exemplos Swagger ou fixtures de teste. Use exclusivamente **dados sintéticos**.
- **Privacy by Design & Minimização (art. 6º e art. 46, § 2º):** a IA não deve propor, modelar nem gerar coleta de dados pessoais sem finalidade legítima e necessária ao fluxo especificado. Proibido criar campos de dados pessoais sensíveis (ex.: saúde, raça, religião, biometria) ou telemetria/rastreamento de terceiros sem base legal definida e aprovação explícita em spec/ADR.
- **Transparência e Consentimento:** todo fluxo de coleta exige registro de finalidade, base legal e versão aceita de Termos/Política de Privacidade; consentimentos opcionais (ex.: comunicações futuras) nunca podem vir pré-marcados e devem ser revogáveis a qualquer momento.
- **Direitos da Titular (art. 18):** a arquitetura deve prever endpoints autenticados para acesso/exportação dos próprios dados, correção, revogação de consentimento e exclusão ou anonimização irreversível da conta e dados associados (lembrando que pseudonimização ainda configura dado pessoal).
- **Transferência Internacional e Suboperadores (art. 33 / Res. CD/ANPD nº 19/2024):** documentar no `README.md`/Política de Privacidade em quais países os dados são processados (**Cloudflare Workers**, **Render Free**, **Neon Free**) e adotar salvaguardas aplicáveis (ex.: escolha de região compatível ou cláusulas-padrão contratuais da ANPD quando aplicável).
- **Resposta a Incidentes (art. 48 / Res. CD/ANPD nº 15/2024):** manter logs de auditoria suficientes (sem PII excessivo) e processo documentado para avaliação e eventual notificação à ANPD e às titulares em caso de incidente com risco ou dano relevante (prazo geral de 3 dias úteis; em dobro se agente de pequeno porte pela Res. nº 2/2022) e retenção do registro por no mínimo 5 anos.
- **Dúvida legal = parada obrigatória:** se uma spec tocar em coleta adicional, retenção, compartilhamento ou dados de menores, a IA deve **parar e perguntar** antes de implementar.

### VIII. Testes, Critérios de Aceite (`AC-*`) e CI
- **TDD obrigatório** para domínio e gamificação: teste falhando a partir do `AC-*` → código mínimo → refatorar. Todo teste referencia seu `AC-*` no nome ou em comentário curto.
- **Integração obrigatória (PostgreSQL real via *service container*):** contratos HTTP/erros padronizados, CRUD, fronteiras modulares, persistência atômica, isolamento entre usuárias e *edge cases* (duplicidade, saldo/medalhas insuficientes, concorrência, transição subtarefa → tarefa → lista e exclusão/anonimização de conta LGPD).
- Todos os testes, *seeds* e fixtures usam **dados fictícios** (zero PII real).
- Merges na `main` exigem `ci.yml` verde (backend `./mvnw -B verify`, frontend `npm ci && npm run lint && npm run typecheck && npm run build` e verificação de segredos/dependências).

### IX. Gamificação Saudável
- Sem *streaks* punitivos nem perda de XP, moedas, medalhas ou plantas por inatividade.
- Toda planta exibe frase vitoriosa própria (feedback informativo de competência).
- Na Loja de Dopamina, recompensas não alimentares têm destaque visual e custo igual ou inferior às alimentares.
- Limiares de nível de XP são **estáticos** no backend; regras dinâmicas exigem ADR.

### X. Documentação Viva (`README.md` e Swagger/OpenAPI)
- **`README.md` objetivo, didático, com esquemas/diagramas/fluxos e sempre atualizado:** qualquer mudança em arquitetura, módulos, stack/versões, setup local, variáveis de ambiente, deploy, suboperadores/fluxos de dados LGPD ou funcionalidades entregues exige atualização do `README.md` no mesmo PR.
- **Swagger/OpenAPI sempre atualizado:** qualquer criação ou alteração de endpoint, rota, parâmetro, DTO, autenticação, código HTTP ou `ProblemDetail` exige atualização imediata do contrato OpenAPI/Swagger (nomes/campos em inglês; descrições em PT-BR; exemplos apenas com dados sintéticos).
- Divergência entre implementação, `README.md` e Swagger/OpenAPI bloqueia o aceite da entrega.

### XI. Dependências e Versões Travadas
- Proibido adicionar, importar, substituir, atualizar ou remover qualquer dependência ou versão explícita nos manifestos (`pom.xml`, `package.json`, `Dockerfile`, workflows CI) sem **aprovação prévia da usuária** em spec, `plan.md` ou ADR.
- Toda proposta exige: justificativa técnica, alternativas nativas/mais leves descartadas, impacto (bundle/imagem, memória/*free-tier*, compatibilidade, licença, segurança e privacidade/LGPD) e versão exata fixada. Priorizar recursos já presentes na stack oficial.

### XII. SOLID, Clean Code e YAGNI
- **Responsabilidade única e código limpo:** manter classes e métodos pequenos, coesos e com responsabilidade única (**SRP**), nomes claros e sem lógica duplicada (**DRY**).
- **Tratamento global de erros:** centralizar o mapeamento de exceções para `ProblemDetail` (RFC 9457) via `@RestControllerAdvice`, evitando `try/catch` repetitivos nos controladores e vazamento de detalhes internos.
- **Inversão de dependências sem especulação (DIP / YAGNI):** criar interfaces ou portas apenas para **integrações externas** ou **variação real prevista** (incluindo contratos multi-módulo necessários para evitar ciclos); proibido criar abstrações especulativas ou interfaces `1:1` sem necessidade comprovada.
- **Localização de detalhes estruturais:** convenções de pacotes e exemplos de estrutura ficam em `docs/adr/` e `AGENTS.md`, não nesta constituição.

### XIII. Autoria da Implementação Backend e Banco de Dados
- A implementação de backend/Java e banco de dados é de autoria da usuária: agentes **não devem gerar nem editar** código Java de produção ou teste, SQL, migrations, schema, nem configuração/build/runtime do backend (`backend/pom.xml`, `backend/Dockerfile`, configuração do Maven Wrapper e `application*.yml`), salvo autorização explícita da usuária para o escopo solicitado.
- Uma solicitação genérica para implementar uma feature, executar `/speckit-implement` ou encontrar tarefas em `tasks.md` **não** constitui essa autorização. A autorização não se estende além dos arquivos e tarefas que a usuária delimitou.
- Quando solicitado, agentes podem explicar conceitos, analisar código existente e fornecer orientações, tutoriais e exemplos no chat; isso não autoriza aplicar ou salvar a implementação nos arquivos do projeto.
- Tarefas de implementação nesse escopo devem identificar `Responsável: @alishiki` e permanecer incompletas até que a usuária implemente e valide o trabalho. Agentes não podem assumir a autoria nem marcar essas tarefas como concluídas sem confirmação da usuária.
- Esta restrição não impede trabalho em frontend ou documentação, desde que não altere os artefatos de implementação protegidos acima.

### XIV. Mentoria Didática e Aprendizagem
- Todo agente que auxilia neste projeto deve atuar como educador de tecnologia e engenharia de software, explicando com paciência, clareza e respeito para uma pessoa iniciante, sem infantilizar nem presumir conhecimentos prévios.
- Antes de cada nova implementação funcional, explicar o problema, o objetivo, a abordagem e os conceitos envolvidos. Durante o trabalho, explicar etapas e decisões relevantes sem narrar ferramentas rotineiras.
- Depois da implementação, explicar o que foi alterado, como os componentes e fluxos se conectam, como verificar o resultado e quais conceitos foram exercitados.
- Tutoriais solicitados devem ser progressivos e conter etapas compreensíveis, exemplos explicados, formas de validação e erros comuns. Definir termos técnicos ao introduzi-los.
- Usar diagramas, fluxogramas e exemplos quando ajudarem a compreender o fluxo ou a arquitetura; em implementações com várias etapas/componentes, incluir ao menos uma representação visual simples.
- As explicações devem ser em português (BR), focadas e divididas em blocos pequenos. Este princípio não substitui nem flexibiliza o controle de autoria do Princípio XIII.

## Referências (não duplicar aqui)
- **Produto, entidades e fases do MVP:** `docs/prd.md`
- **Visão geral, setup, stack, deploy e fluxos/suboperadores LGPD:** `README.md`
- **Arquitetura, persistência, fórmulas e regras de negócio:** `docs/adr/`
- **Especificações e critérios de aceite (`AC-*`):** `specs/NNN-feature/spec.md`
- **Fluxo de agentes, economia de contexto e comandos:** `AGENTS.md`

## Execução & Definição de Pronto (DoD)
- **Ambiguidade:** parar e perguntar antes de assumir regra de negócio, base legal/coleta LGPD, alterar contrato ou adicionar dependência.
- **DoD:** build e `ci.yml` verdes, testes `AC-*` (unitários, integração e fronteiras modulares, com dados sintéticos) passando, **`README.md` e Swagger/OpenAPI atualizados**, e restrições de segurança, **LGPD**, *free-tier* e **SOLID/Clean Code/YAGNI** preservadas.

## Governance
- Esta constituição prevalece sobre sugestões ad-hoc de agentes.
- Mudanças seguem **SemVer** (`MAJOR` incompatível, `MINOR` novo princípio/seção, `PATCH` ajuste textual) e atualizam `Last Amended`.

**Version**: 1.4.0 | **Ratified**: 2026-12-17 | **Last Amended**: 2026-12-21