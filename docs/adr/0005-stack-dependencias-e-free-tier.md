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
| Linguagem Backend | **Java 25 (Zulu)** | Imagem Docker: `azul/zulu-openjdk:25-jre-alpine` (ou `25-jre-headless` caso disponível no momento do build; confirmar tag exata na `spec 001`). Localmente há Oracle JDK `25.0.2` (alinhar para Zulu se desejar paridade total). |
| Build Tool Backend | **Apache Maven `3.9.16`** | Via Maven Wrapper (`./mvnw` / `mvnw.cmd`) em `backend/`. |
| Framework Backend | **Spring Boot `4.2.0`** | Inclui Spring Framework `7.1`, Spring Security `7.2.0`, Micrometer `1.18`. |
| Arquitetura Modular | **Spring Modulith `2.2.0`** (`spring-modulith-bom`) | Fronteiras verificadas em build + persistência transacional de eventos via JDBC. |
| Banco de Dados | **PostgreSQL (Neon Free)** | 1 GB, 100 CU-hours/mês, 5 GB egress, 10 branches, *scale-to-zero* em 5 min, *Instant Restore* 6 h, região **US East**. |
| Hospedagem Backend | **Render Free** | Docker, 0.1 CPU / 512 MB RAM, 750 h/mês, região **US East**. |
| Runtime Frontend | **Node.js `24.x`** (local `24.15.0` / `npm.cmd 11.12.1`) | Travar versão no `ci.yml` e `.nvmrc` (ou `engines` no `package.json`). |
| Frontend & Hosting | **React + TypeScript + Vite** no **Cloudflare Pages** | Versões exatas gravadas em `package.json` + `package-lock.json` na `spec 001`. |
| E-mail Transacional | **Resend Free** (API REST HTTPS) | 3.000/mês, 100/dia, sem SDK extra (usa `RestClient` nativo). |
| CI/CD | **GitHub Actions** (`ci.yml`) | PostgreSQL real via *service container* + build/lint/typecheck/test + verificação de segredos/dependências. |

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

Versões exatas serão travadas no primeiro `npm install` da `spec 001` (sem `^`/`~` soltos e com `package-lock.json` commitado):

- **Runtime:** `react`, `react-dom` (estáticos, zero biblioteca pesada de UI/animação/estado global no MVP — usar React Context + hooks + `fetch` tipado + CSS nativo).
- **Dev/Build:** `vite`, `@vitejs/plugin-react`, `typescript`, `eslint` (+ plugins recomendados de React/TS), `@types/react`, `@types/react-dom`.
- **Qualquer pacote adicional** (ex.: router como `react-router-dom`, framework de testes como `vitest`, lib de ícones) **exige aprovação explícita** na spec/plan correspondente antes de ser instalado (Princípio XI).

### 4. Ajuste Operacional JVM & Container (Render Free — 512 MB RAM)

- Dockerfile multi-stage (`maven:3.9.16-eclipse-temurin-25` ou Zulu builder → runtime `azul/zulu-openjdk:25-jre-*` sem root, `USER`).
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
- **Custos / Atenções:** confirmar tags exatas de imagem Docker Zulu 25 e starters modularizados do Boot 4.2 na execução da `spec 001` (sem alterar as versões principais aprovadas); os scanners aprovados consomem minutos de CI, mas não alteram o free-tier de produção nem os manifests de dependências.
