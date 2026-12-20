# Plano de Implementação: Platform Bootstrap

**Branch**: `001-platform-bootstrap` | **Data**: 2026-12-18 | **Spec**: [spec.md](./spec.md)

## Resumo

Reorganizar o repositório como monorepo `backend/` + `frontend/`, inicializar o backend Java 25/Spring Boot 4.2.0 com os seis módulos Spring Modulith, PostgreSQL/Flyway, segurança *default deny*, saúde e contrato OpenAPI; criar o scaffold React + TypeScript + Vite com tratamento de *cold start*; publicar os assets estáticos do frontend em Cloudflare Workers via Wrangler; e configurar CI para PostgreSQL real, builds, segredos e vulnerabilidades. Serão usadas somente dependências aprovadas no ADR-0005 e CLIs de CI aprovadas pela spec.

## Contexto Técnico

**Linguagem/Versão**: Java 25 (Zulu), TypeScript 6.0.3; Node.js 24.15.0, npm 11.12.1; Apache Maven Wrapper 3.9.16.

**Dependências Primárias**: Spring Boot 4.2.0, Spring Security 7.2.0, Spring Modulith 2.2.0, Flyway e `NamedParameterJdbcTemplate`; `springdoc-openapi-starter-webmvc-ui` 3.1.1; frontend com as versões exatas aprovadas no ADR-0005: React/React DOM 19.3.1, Vite 8.4.4, `@vitejs/plugin-react` 6.3.1, TypeScript 6.0.3, ESLint 10.17.0, Wrangler 4.176.0, além dos tipos e plugins aprovados.

**Armazenamento**: PostgreSQL; apenas a tabela técnica `event_publication` nesta feature, criada por Flyway. Sem tabelas de negócio.

**Testes**: JUnit/Spring Boot Test/Spring Modulith Test no backend, com PostgreSQL real; `npm run lint`, `npm run typecheck`, `npm run build` e `npx wrangler deploy --dry-run` no frontend; validações de segurança/dependências no GitHub Actions.

**Plataforma Alvo**: CI GitHub Actions; builder Docker `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` com Maven Wrapper 3.9.16 e runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23` no Render Free (512 MB); assets frontend estáticos em Cloudflare Workers via Workers Builds.

**Tipo de Projeto**: Aplicação web monolítica modular com frontend React e API REST Spring Boot.

**Metas de Desempenho**: Manter o backend dentro de 512 MB com `-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError`; pool HikariCP de 4 conexões e timeout de conexão de 15 s. O endpoint `/api/v1/health` não consulta o banco; o frontend tolera o *cold start* do backend.

**Restrições**: Somente os seis módulos e contratos desta spec; acesso a dados via JDBC/Flyway; CORS por origem exata; cabeçalhos padrão do Spring Security habilitados sem customizações; `/api/v1/health` e `/actuator/health` públicos e demais rotas bloqueadas por padrão. A rota de readiness `/actuator/health` será um adaptador MVC sobre a agregação `HealthEndpoint` do Actuator: excluir a exposição HTTP nativa de `health`, manter `management.endpoint.health.show-details=never`, retornar somente `status: UP` quando pronto e usar o formatador `ProblemDetail` compartilhado para `503` quando não estiver pronto. O agregador fica disponível pela exposição JMX restrita a `health`, necessária no Boot 4 para mantê-lo ativo sem publicar a rota HTTP nativa. Não depender do `@RestControllerAdvice` para transformar a resposta normal do Actuator. OpenAPI/Swagger habilitados apenas fora de `prod`; sem novas dependências Maven e apenas dependências npm aprovadas, incluindo Wrangler `4.176.0`. Todas as versões frontend aprovadas serão fixadas sem `^`/`~` nos manifestos e lockfile. Advisories altos/críticos sem correção upstream falham o CI e bloqueiam o merge, sem supressão automática.

**Exceção aprovada pela usuária em 2026-12-19**: declarar `spring-boot-maven-plugin` em `backend/pom.xml`, sem versão própria (gerenciada pelo parent Spring Boot 4.2.0), para produzir o JAR executável requerido pelo container. A primeira execução de T054 confirmou que o JAR sem o plugin não tinha `Main-Class` (`no main manifest attribute`) e o container não iniciava. A inclusão ativa o empacotamento/repackage já fornecido pela stack aprovada; não adiciona dependência de runtime nem versão externa.

**Aprovação registrada pela usuária em 2026-12-19**: migrar Cloudflare Pages para Workers Static Assets e adicionar Wrangler `4.176.0` como `devDependency` exata. A licença é MIT ou Apache-2.0; a ferramenta só é usada em build/deploy/preview e não entra no bundle cliente. Workers Builds executa na raiz `/frontend`, com `npm run build`, `npx wrangler deploy` e `npx wrangler preview`; o config aponta `./dist` e usa fallback SPA. A URL pública do Worker deve ser autorizada no CORS do backend no Render.

**Escopo**: Estrutura do monorepo, seis módulos vazios e verificados, API de saúde, configuração técnica/eventos, scaffold frontend e publicação como Workers Static Assets via Wrangler, Dockerfile, CI e documentação atualizada. Autenticação, dados de domínio, moedas e endpoints de negócio ficam fora desta feature.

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
    │   ├── shared/web/      # ProblemDetailFactory, saúde e componentes web compartilhados
    │   ├── identity/
    │   ├── tasks/
    │   ├── gamification/
    │   ├── garden/
    │   ├── avatar/
    │   └── shop/
    ├── main/resources/
    │   ├── application*.yml # exclui a exposição HTTP nativa de health
    │   └── db/migration/V0001__platform_event_publication.sql
    └── test/java/org/gamifiedtodo/
        ├── ModularityTests.java
        └── testes de integração e contrato
frontend/
├── package.json
├── package-lock.json
├── wrangler.jsonc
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
