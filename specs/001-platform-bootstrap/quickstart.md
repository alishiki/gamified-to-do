# Guia de Início Rápido de Validação: Platform Bootstrap

Este guia valida os critérios de aceite da spec `001` depois da implementação. Todos os valores locais abaixo são sintéticos; não use credenciais reais em comandos, logs ou commits.

## Pré-requisitos

- Java 25; Maven Wrapper fornecido em `backend/`.
- Node.js `24.15.0` e npm `11.12.1`.
- Docker para PostgreSQL local e construção da imagem.
- Git Bash/WSL apenas para scripts `.sh` do Spec Kit. No PowerShell, use os comandos Windows abaixo.

## 1. Subir PostgreSQL local

No PowerShell:

```powershell
docker run --name gamified-todo-postgres -e POSTGRES_DB=gamified_todo -e POSTGRES_USER=app -e POSTGRES_PASSWORD=local-only-synthetic -p 5432:5432 -d postgres:16
```

Configure variáveis sintéticas para a execução local:

```powershell
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/gamified_todo"
$env:SPRING_DATASOURCE_USERNAME = "app"
$env:SPRING_DATASOURCE_PASSWORD = "local-only-synthetic"
$env:APP_ALLOWED_ORIGINS = "http://localhost:5173"
```

## 2. Validar backend e PostgreSQL

```powershell
Set-Location backend
.\mvnw.cmd -B verify
```

**Resultado esperado**: build concluído; Flyway aplica `V0001__platform_event_publication.sql` no PostgreSQL real; `ModularityTests` não encontra ciclos/fronteiras inválidas; testes cobrem `/api/v1/health`, `/actuator/health`, CORS, `ProblemDetail`, segurança e contrato OpenAPI.

Após executar a aplicação com perfil não `prod`, verificar:

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
Invoke-RestMethod http://localhost:8080/actuator/health
Invoke-WebRequest http://localhost:8080/v3/api-docs
```

**Resultado esperado**: liveness retorna `UP` sem consultar o banco; readiness usa um adaptador MVC em `/actuator/health` sobre a agregação `HealthEndpoint` do Actuator, retorna apenas `status: UP` quando pronto e `503` com `application/problem+json`, título `Serviço indisponível` e detalhe `A aplicação não está pronta para atender solicitações.` quando o banco não estiver pronto. A exposição HTTP nativa do endpoint `health` do Actuator fica excluída para evitar conflito de rota. OpenAPI fica disponível fora de `prod`. Uma rota bloqueada retorna `403` com `application/problem+json`. No perfil `prod`, OpenAPI/Swagger permanecem desabilitados e as variáveis obrigatórias ausentes causam falha rápida.

## 3. Validar frontend

Em outro terminal PowerShell, na raiz:

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run lint
npm.cmd run typecheck
npm.cmd run build
```

**Resultado esperado**: todos os comandos passam e `frontend/dist/` é gerado. Com a API indisponível/lenta ou respondendo 502/503, a tela apresenta mensagem acessível de jardim acordando e novas tentativas com *backoff* limitado; com status `UP`, exibe a tela inicial conectada.

## 4. Validar imagem e CI

Construir a imagem a partir da raiz:

```powershell
docker build -t gamified-to-do-backend .\backend
```

**Resultado esperado**: builder `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` com Maven Wrapper 3.9.16; runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`, processo não-root, sem artefatos de desenvolvimento e flags de memória/GC definidas conforme AC-011.

O workflow `.github/workflows/ci.yml` deve executar em pull requests para `main` e pushes em `main`: `.\mvnw -B verify` com PostgreSQL service, validações npm, Gitleaks e OSV-Scanner nas versões fixadas no workflow, além de `npm audit --omit=dev --audit-level=high`. Advisories altos/críticos bloqueiam o CI mesmo sem correção upstream; não há supressão automática, e exceções exigem aprovação explícita da usuária com registro do advisory e risco. Nenhum plugin é adicionado aos manifestos.

## Notas de branch e limpeza

- A branch local foi renomeada para `main` sem reescrever histórico. Para definir `main` como branch padrão remota, a mantenedora deve acessar **GitHub → Settings → General → Default branch** e selecionar `main`; não fazer *force push* como parte desta feature.
- Quando terminar, pare somente o container nomeado neste guia:

```powershell
docker stop gamified-todo-postgres
docker rm gamified-todo-postgres
```
