# ADR-0005 — Stack, Versões Travadas, Registro de Dependências e Limites Free-Tier

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios IV, VIII, X, XI

---

## Contexto

O **Princípio IV** trava a infraestrutura *free tier* e a stack base, e o **Princípio XI** proíbe adicionar, remover ou alterar qualquer dependência ou versão explícita nos manifestos (`pom.xml`, `package.json`, `Dockerfile`, workflows CI) sem **aprovação prévia da usuária** em spec, `plan.md` ou ADR, contendo justificativa, alternativas descartadas, impacto e versão exata.

Este ADR formaliza a aprovação inicial da stack base que será aplicada a partir de `specs/001-platform-bootstrap`.

---

## Decisão

### 1. Stack e Runtime Travados

| Camada | Tecnologia / Versão Exata | Observações |
| --- | --- | --- |
| Linguagem Backend | **Java 25 (Zulu)** | Builder: `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23`; runtime: `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`. Tags oficiais específicas aprovadas em 2026-12-18; o Maven Wrapper fornece Maven `3.9.16`. |
| Build Tool Backend | **Apache Maven `3.9.16`** | Via Maven Wrapper (`./mvnw` / `mvnw.cmd`) em `backend/`. |
| Framework Backend | **Spring Boot `4.2.0`** | Inclui Spring Framework `7.1`, Spring Security `7.2.0`, Micrometer `1.18`. |
| Arquitetura Modular | **Spring Modulith `2.2.0`** (`spring-modulith-bom`) | Fronteiras verificadas em build + persistência transacional de eventos via JDBC. |
| Banco de Dados | **PostgreSQL (Neon Free)** | 1 GB, 100 CU-hours/mês, 5 GB egress, 10 branches, *scale-to-zero* em 5 min, *Instant Restore* 6 h, região **US East**. |
| Hospedagem Backend | **Render Free** | Docker, 0.1 CPU / 512 MB RAM, 750 h/mês, região **US East**. |
| Runtime Frontend | **Node.js `24.x`** (local `24.15.0` / `npm.cmd 11.12.1`) | Travar versão no `ci.yml` e `.nvmrc` (ou `engines` no `package.json`). |
| Frontend & Hosting | **React + TypeScript + Vite** como *Static Assets* no **Cloudflare Workers**, publicados com Wrangler | Versões exatas gravadas em `package.json` + `package-lock.json` na `spec 001`; build de `frontend/dist` e previews por branch. |
| E-mail Transacional | **Resend Free** (API REST HTTPS) | 3.000/mês, 100/dia, sem SDK extra (usa `RestClient` nativo). |
| CI/CD | **GitHub Actions** (`ci.yml`) + **Cloudflare Workers Builds** | GitHub Actions valida PostgreSQL real, build/lint/typecheck/test e segurança; Workers Builds publica frontend em `main` e cria previews por branch. |

### 2. Registro de Dependências Backend Aprovadas (`backend/pom.xml`)

> As versões de starters Spring Boot são gerenciadas por `spring-boot-starter-parent:4.2.0`; as de Spring Modulith por `spring-modulith-bom:2.2.0`. Nomes exatos de starters modularizados do Boot 4.2 serão validados pelo `./mvnw -B verify` na `spec 001` (qualquer dependência fora desta lista exige nova aprovação).

| Artefato Maven | Versão / BOM | Justificativa | Alternativa mais leve descartada | Impacto (RAM / Free-tier / Licença / Segurança / LGPD) |
| --- | --- | --- | --- | --- |
| `spring-boot-starter-webmvc` | Boot `4.2.0` | API REST MVC (Tomcat embarcado), `@Valid`, `ProblemDetail` | WebFlux (mais complexo para JDBC bloqueante) | Base da API; Apache 2.0; zero coleta LGPD |
| `spring-boot-starter-security` | Boot `4.2.0` (Security `7.2.0`) | Filtros, CORS, `BCrypt`, proteção de rotas | Auth manual (alto risco de falha) | Baixo; Apache 2.0; essencial para Princípio VI |
| `spring-boot-starter-oauth2-resource-server` | Boot `4.2.0` | Codificação/validação JWT nativa (Nimbus/Spring) | `jjwt` (dependência externa adicional) | Reaproveita ecossistema Spring; Apache 2.0 |
| `spring-boot-starter-validation` | Boot `4.2.0` | Bean Validation (`@Valid`, Jakarta) nos DTOs | Validação manual repetitiva | Baixo; Apache 2.0; mitiga payloads inválidos |
| `spring-boot-starter-jdbc` | Boot `4.2.0` | `NamedParameterJdbcTemplate` + HikariCP | Spring Data JPA/Hibernate (mais pesado em 512 MB) | Economia relevante de heap e cold start; Apache 2.0 |
| `spring-boot-starter-flyway` | Boot `4.2.0` | Migrações versionadas imutáveis | Scripts manuais (proibidos pelo Princípio V) | Executa só no startup; Apache 2.0 |
| `flyway-database-postgresql` | Boot `4.2.0` | Suporte específico do Flyway ao PostgreSQL | Nenhuma (requerido pelo Flyway modular) | Mínimo; Apache 2.0 |
| `postgresql` (`runtime`) | Boot `4.2.0` | Driver JDBC oficial PostgreSQL | Nenhuma | ~1 MB JAR; BSD-2-Clause |
| `spring-boot-starter-actuator` | Boot `4.2.0` | Apenas `/actuator/health` (liveness/readiness Render) | Controller manual (perde checks de DB integrados) | Baixo com endpoints restritos; Apache 2.0 |
| `spring-boot-starter-restclient` *(confirmar se necessário no Boot 4.2)* | Boot `4.2.0` | Cliente HTTPS nativo para API do Resend | SDK Resend / Apache HttpClient | Mínimo; Apache 2.0; só envia e-mail transacional |
| `spring-modulith-starter-core` | Modulith `2.2.0` | Validação de módulos e named interfaces | Disciplina manual sem verificação | Mínimo em runtime; Apache 2.0 |
| `spring-modulith-starter-jdbc` | Modulith `2.2.0` | Persistência transacional de eventos (sem JPA) | Broker externo (Kafka/RabbitMQ inviáveis no free tier) | Usa o mesmo PostgreSQL; zero infra extra; Apache 2.0 |
| `springdoc-openapi-starter-webmvc-ui` | **`3.1.1`** | Gera OpenAPI 3 + Swagger UI vivo em PT-BR (Princípio X) | `openapi.yaml` manual (alto risco de drift) | +~5–10 MB RAM / imagem; Apache 2.0; exemplos sintéticos apenas; desabilitar/restringir se necessário em prod após revisão |
| `spring-boot-starter-test` (`test`) | Boot `4.2.0` | JUnit, AssertJ, MockMvc/SpringBootTest | Nenhuma | Zero impacto em prod; Apache 2.0 |
| `spring-security-test` (`test`) | Boot `4.2.0` | Testes de autenticação/JWT/CSRF/autorização | Nenhuma | Zero impacto em prod; Apache 2.0 |
| `spring-modulith-starter-test` (`test`) | Modulith `2.2.0` | `ApplicationModules.verify()` e testes de eventos | ArchUnit manual duplicado | Zero impacto em prod; Apache 2.0 |

### 3. Registro de Dependências Frontend Aprovadas (`frontend/package.json`)

A usuária aprovou em 2026-12-18 as versões estáveis exatas abaixo, consultadas no registro npm. Devem ser gravadas sem `^`/`~` em `package.json` e `package-lock.json` antes da implementação do scaffold:

| Pacote | Versão aprovada | Uso e justificativa | Alternativa descartada | Impacto |
| --- | --- | --- | --- | --- |
| `react`, `react-dom` | `19.3.1` | UI React do MVP; usar Context, hooks, `fetch` e CSS nativos. | Framework/UI ou biblioteca pesada de estado/animação. | Runtime; MIT; bundle do scaffold, sem coleta adicional de dados. |
| `@types/react`, `@types/react-dom` | `19.3.4`, `19.3.0` | Tipos para os pacotes React aprovados. | Tipagem manual incompleta. | Somente desenvolvimento; MIT. |
| `vite`, `@vitejs/plugin-react` | `8.4.4`, `6.3.1` | Servidor de desenvolvimento e build estático React; o plugin declara compatibilidade com Vite 8. | Bundler/framework adicional. | Somente build; MIT. |
| `typescript` | `6.0.3` | Verificação estática e build tipado; versão compatível com `typescript-eslint` aprovado. | JavaScript sem verificação estática. | Somente build; Apache-2.0. |
| `eslint`, `@eslint/js` | `10.17.0`, `10.0.1` | Lint com configuração flat atual. | Lint manual ou ferramenta adicional. | Somente desenvolvimento; MIT. |
| `typescript-eslint`, `eslint-plugin-react-hooks`, `eslint-plugin-react-refresh`, `globals` | `8.76.0`, `7.1.1`, `0.5.8`, `17.15.0` | Regras de lint para TypeScript, hooks e refresh React, e globais do navegador. | Regras próprias duplicadas ou outro linter. | Somente desenvolvimento; MIT; sem impacto no runtime. |
| `wrangler` | `4.176.0` | CLI oficial do Cloudflare Workers para validar configuração, publicar assets estáticos e criar previews a partir de `frontend/`. | `npx` sem versão fixa poderia baixar versões diferentes; fluxo manual de upload não reproduz build, preview nem histórico de versões. | Somente desenvolvimento/deploy; MIT ou Apache-2.0; pacote de aproximadamente 9 MB instalado no ambiente de build, não incluído no bundle do navegador; sem lógica dinâmica nem coleta adicional de dados. Requisições de assets estáticos são gratuitas e ilimitadas; código dinâmico futuro obedecerá à quota Workers Free. |

As versões iniciais foram consultadas em 2026-12-18. A usuária aprovou em 2026-12-19 adicionar `wrangler` `4.176.0` como `devDependency` exata para o novo fluxo Workers Builds; a versão foi conferida no registro npm no momento da aprovação. `typescript-eslint` `8.76.0` declara suporte a TypeScript `<6.1.0`, portanto TypeScript `6.0.3` é a versão estável mais recente compatível consultada. Qualquer pacote adicional (por exemplo, router, framework de testes ou biblioteca de ícones) exige aprovação prévia explícita em spec/plan/ADR, conforme Princípio XI.

### 4. Ajuste Operacional JVM & Container (Render Free — 512 MB RAM)

- Dockerfile multi-stage com builder `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` e runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`; executar Maven Wrapper `3.9.16` no builder e o runtime sem root.
- Flags JVM obrigatórias:
  ```text
  -XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom
  ```
- Pool HikariCP: `maximum-pool-size=4`, `minimum-idle=1`, `connection-timeout=15000`.
- Threads Tomcat contidas (`server.tomcat.threads.max=20`) para evitar picos de pilha em 512 MB.
- **Cold start (~1 min):** frontend exibe banner acolhedor com *retry* progressivo ao receber timeout/erro de rede na primeira chamada (ex.: *"Acordando seu jardim... só um instante!"*).

### 5. CI/CD e Verificação de Segredos/Dependências

- `ci.yml` em PRs e pushes para `main`:
  - Backend: `./mvnw -B verify` (com `services.postgres` real em PostgreSQL 16/17 compatível com Neon).
  - Frontend: `npm ci && npm run lint && npm run typecheck && npm run build`.
  - Segredos/dependências: `gitleaks` `8.30.1`, `npm audit --omit=dev --audit-level=high` com npm `11.12.1` e `osv-scanner` `2.8.0`, todos fixados no workflow; verificar as versões instaladas antes de executar os scanners. As versões foram verificadas nas [releases oficiais do gitleaks](https://github.com/gitleaks/gitleaks/releases/tag/v8.30.1) e do [osv-scanner](https://github.com/google/osv-scanner/releases/tag/v2.8.0), em 2026-12-18.
  - Política para `npm audit`: qualquer advisory de severidade alta/crítica em dependência de produção falha o CI, mesmo sem correção upstream; não há supressão automática nem allowlist implícita. O merge permanece bloqueado até correção ou aprovação explícita de uma exceção pela usuária, registrada com o advisory e o risco.

#### Aprovação dos scanners de CI (Princípio XI)

Esta decisão aprova explicitamente o uso dos binários `gitleaks` `8.30.1` e `osv-scanner` `2.8.0` no workflow, além do comando nativo `npm audit`. As versões devem permanecer exatas no CI; qualquer atualização exige nova aprovação conforme o Princípio XI.

| Ferramenta | Justificativa técnica | Alternativas descartadas | Impacto aprovado |
| --- | --- | --- | --- |
| `gitleaks` `8.30.1` (MIT) | Detecta segredos introduzidos no repositório durante a verificação de CI, sem plugin de build. | Revisão manual não é repetível nem suficiente como barreira automatizada; GitHub secret scanning depende de disponibilidade/configuração do recurso no plano do repositório. | Gratuito e executado somente no CI; sem consumo de RAM do runtime, sem alteração de imagem Docker e sem dependência/plugin em `pom.xml` ou `package.json`. Aumenta a detecção preventiva de credenciais; analisar o conteúdo versionado, nunca enviar credenciais ao scanner. |
| `osv-scanner` `2.8.0` (Apache-2.0) | Verifica vulnerabilidades conhecidas nos manifests Maven e lockfile npm numa única etapa automatizada, incluindo o ecossistema Maven. | `npm audit` cobre apenas npm; análise manual ou verificações isoladas por ecossistema não fornecem a mesma cobertura integrada no CI. | Gratuito e executado somente no CI; pode consumir minutos de runner e consultar advisories públicos OSV usando identificadores/versões de dependências. Sem impacto no runtime e sem dependência/plugin em `pom.xml` ou `package.json`; não fornecer credenciais ou dados pessoais ao scanner. |

O workflow deve baixar os binários oficiais nas versões acima, confirmar suas versões e executar `osv-scanner` sobre `backend/pom.xml` e `frontend/package-lock.json`. `gitleaks` verifica o conteúdo versionado. Nenhuma ferramenta é adicionada aos manifests Maven/npm nem à imagem de produção.

---

## Alternativas Descartadas

- **Testcontainers no CI:** mais pesado em startup e exige Docker-in-Docker; o Princípio VIII já determina PostgreSQL real via *service container* no GitHub Actions.
- **Redis / RabbitMQ / Grafana stack:** fora do orçamento *free tier* e desnecessário para instância única.
- **Frontend com engine 2D pesada (Phaser/PixiJS/Canvas complexo):** rejeitada pelo Princípio IV em favor de SVGs modulares em camadas servidos estaticamente.

---

## Consequências

- **Positivas:** controle total de RAM, zero drift de Swagger/OpenAPI, custo zero de infraestrutura no MVP e governança explícita de licenças e dependências.
- **Custos / Atenções:** validar no build da `spec 001` a disponibilidade das tags Zulu aprovadas e dos starters modularizados do Boot 4.2; qualquer substituição de tag ou versão exige nova aprovação prévia conforme o Princípio XI. Os scanners aprovados consomem minutos de CI, mas não alteram o free-tier de produção nem os manifests de dependências.

### 6. Publicação do frontend via Cloudflare Workers Builds (aprovada em 2026-12-19)

- Configuração versionada em `frontend/wrangler.jsonc`, com `assets.directory` em `./dist` e fallback SPA para `index.html`; não há código de aplicação executado no Worker.
- Workers Builds conecta o repositório `alishiki/gamified-to-do` com diretório `/frontend`, comando de build `npm run build`, deploy `npx wrangler deploy` e preview `npx wrangler preview`.
- `VITE_API_BASE_URL` é uma variável pública de build, não um segredo. A origem de produção efetiva do Worker ou do domínio próprio deve ser adicionada explicitamente a `APP_ALLOWED_ORIGINS` no Render. O token de deploy permanece no Cloudflare e nunca no repositório.
- O backend permanece no Render e PostgreSQL permanece no Neon. A usuária informou que o backend e as tabelas já foram provisionados e que algumas variáveis de ambiente foram configuradas; valores e nomes não foram fornecidos nem registrados neste ADR.
