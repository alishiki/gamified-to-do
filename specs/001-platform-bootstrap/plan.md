# Plano de Implementação: Platform Bootstrap

**Branch**: `001-platform-bootstrap` | **Data**: 2026-12-18 | **Spec**: [spec.md](./spec.md)

## Resumo

Reorganizar o repositório como monorepo `backend/` + `frontend/`, inicializar o backend Java 25/Spring Boot 4.2.0 com os seis módulos Spring Modulith, PostgreSQL/Flyway, segurança *default deny*, saúde e contrato OpenAPI; criar o scaffold React + TypeScript + Vite com tratamento de *cold start*; e configurar CI para PostgreSQL real, builds, segredos e vulnerabilidades. Serão usadas somente dependências aprovadas no ADR-0005 e CLIs de CI aprovadas pela spec. Não serão adicionados plugins ao `pom.xml` ou ao `package.json`.

## Contexto Técnico

**Linguagem/Versão**: Java 25 (Zulu), TypeScript; Node.js 24.x; Apache Maven Wrapper 3.9.16.

**Dependências Primárias**: Spring Boot 4.2.0, Spring Security 7.2.0, Spring Modulith 2.2.0, Flyway e `NamedParameterJdbcTemplate`; `springdoc-openapi-starter-webmvc-ui` 3.1.1; React, TypeScript, Vite e ESLint conforme a lista/versionamento aprovados no ADR-0005. Nenhum pacote fora dessa lista nem plugin novo nos manifestos.

**Armazenamento**: PostgreSQL; apenas a tabela técnica `event_publication` nesta feature, criada por Flyway. Sem tabelas de negócio.

**Testes**: JUnit/Spring Boot Test/Spring Modulith Test no backend, com PostgreSQL real; `npm run lint`, `npm run typecheck` (`tsc --noEmit`) e `npm run build` no frontend; validações de segurança/dependências no GitHub Actions.

**Plataforma Alvo**: CI GitHub Actions; backend Docker em Java 25 Zulu no Render Free (512 MB); frontend estático em Cloudflare Pages.

**Tipo de Projeto**: Aplicação web monolítica modular com frontend React e API REST Spring Boot.

**Metas de Desempenho**: Manter o backend dentro de 512 MB com `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError`; pool HikariCP de 4 conexões e timeout de conexão de 15 s. O endpoint `/api/v1/health` não consulta o banco; o frontend tolera o *cold start* do backend.

**Restrições**: Somente os seis módulos e contratos desta spec; acesso a dados via JDBC/Flyway; CORS por origem exata; `/api/v1/health` e `/actuator/health` públicos e demais rotas bloqueadas por padrão; OpenAPI/Swagger habilitados apenas fora de `prod`; CI sem novos plugins/dependências Maven ou npm. As versões das dependências React/TypeScript/Vite aprovadas serão fixadas nos manifestos e lockfile sem ampliar a lista do ADR-0005.

**Escopo**: Estrutura do monorepo, seis módulos vazios e verificados, API de saúde, configuração técnica/eventos, scaffold frontend, Dockerfile, CI e atualização do README. Autenticação, dados de domínio, moedas e endpoints de negócio ficam fora desta feature.

## Verificação da Constituição

**Antes da pesquisa**: PASS.

- Spec aprovada com ACs rastreáveis; implementação seguirá TDD com referências aos ACs.
- Serão respeitados o DAG e os pacotes do ADR-0001, a persistência Flyway/JDBC do ADR-0002 e a lista/versões do ADR-0005.
- Nenhuma tabela de negócio, dado pessoal, endpoint de domínio ou regra econômica será criada.
- CI manterá verificação de segredos e dependências com CLIs gratuitas/open source fixadas por versão. Nenhum plugin será adicionado a `pom.xml` ou `package.json`.
- README e contrato OpenAPI serão alinhados ao que for entregue. Dados e exemplos serão sintéticos.

**Após o desenho**: PASS. A modelagem limita-se à tabela técnica de publicações do Modulith, e o contrato descreve somente os endpoints de saúde permitidos. A pesquisa resolve os detalhes operacionais sem introduzir dependências ou plugins. A migração precisa corresponder exatamente ao schema PostgreSQL do Spring Modulith 2.2.0 e será validada em CI contra PostgreSQL real.

## Estrutura do Projeto

### Documentação da feature

```text
specs/001-platform-bootstrap/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── openapi.yaml
└── tasks.md                 # criado em /speckit-tasks
```

### Código-fonte alvo

```text
.github/workflows/ci.yml
backend/
├── Dockerfile
├── pom.xml
├── mvnw[.cmd]               # Wrapper Maven 3.9.16
└── src/
    ├── main/java/org/gamifiedtodo/
    │   ├── GamifiedTodoApplication.java
    │   ├── shared/web/      # ProblemDetail e componentes web compartilhados
    │   ├── identity/
    │   ├── tasks/
    │   ├── gamification/
    │   ├── garden/
    │   ├── avatar/
    │   └── shop/
    ├── main/resources/
    │   ├── application*.yml
    │   └── db/migration/V0001__platform_event_publication.sql
    └── test/java/org/gamifiedtodo/
        ├── ModularityTests.java
        └── testes de integração e contrato
frontend/
├── package.json
├── package-lock.json
├── index.html
└── src/
    ├── components/
    ├── services/
    └── ...
README.md
```

**Decisão de estrutura**: monorepo web client-server. O `pom.xml` e o pacote Java existentes serão movidos/corrigidos para `backend/` e `org.gamifiedtodo`; o scaffold React será criado em `frontend/`. A raiz continuará contendo documentação, Spec Kit e workflow.

## Rastreamento de Complexidade

Não há violações da Constituição que exijam justificativa. A tabela técnica `event_publication` é a única estrutura persistente nova e é requerida pelo ADR-0002 e pela spec.
