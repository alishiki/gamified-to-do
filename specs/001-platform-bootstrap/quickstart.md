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
docker run --name gamified-todo-postgres -e POSTGRES_DB=gamifiedtodo -e POSTGRES_USER=gamifiedtodo -e POSTGRES_PASSWORD=local-only-synthetic -p 5432:5432 -d postgres:16
```

Configure variáveis sintéticas para a execução local:

```powershell
$env:SPRING_PROFILES_ACTIVE = "local" (muda o perfil para local)
$env:DB_HOST = "localhost"
$env:DB_PORT = "5432"
$env:DB_NAME = "gamifiedtodo"
$env:DB_USERNAME = "gamifiedtodo"
$env:DB_PASSWORD = "local-only-synthetic"
$env:APP_ALLOWED_ORIGINS = "http://localhost:5173"
```

## 2. Validar backend e PostgreSQL

```powershell
Set-Location backend
.\mvnw.cmd -B verify (esse roda os testes unitários que forçam o perfil prd)
.\mvnw.cmd spring-boot:run (esse roda a aplicação com perfil local)
```

**Resultado esperado**: build concluído; Flyway aplica `V0001__platform_event_publication.sql` no PostgreSQL real; `ModularityTests` não encontra ciclos/fronteiras inválidas; testes cobrem `/api/v1/health`, `/actuator/health`, CORS, `ProblemDetail`, segurança e contrato OpenAPI.

Para executar a API localmente, mantenha essas variáveis na mesma janela PowerShell, entre em `backend/` e rode `.\mvnw.cmd spring-boot:run` (perfil padrão `local`). Se preferir, abra `backend/` no IntelliJ IDEA e execute `org.gamifiedtodo.GamifiedTodoApplication` com as mesmas variáveis. A API precisa estar em execução antes de validar a tela conectada.

Verifique:

```powershell
Invoke-RestMethod http://localhost:8080/api/v1/health
Invoke-RestMethod http://localhost:8080/actuator/health
Invoke-WebRequest http://localhost:8080/v3/api-docs
```

**Resultado esperado**: liveness retorna `UP` sem consultar o banco; readiness usa um adaptador MVC em `/actuator/health` sobre a agregação `HealthEndpoint` do Actuator, retorna apenas `status: UP` quando pronto e `503` com `application/problem+json`, título `Serviço indisponível` e detalhe `A aplicação não está pronta para atender solicitações.` quando o banco não estiver pronto. A exposição HTTP nativa do endpoint `health` do Actuator fica excluída para evitar conflito de rota. OpenAPI fica disponível fora de `prod`. Uma rota bloqueada retorna `403` com `application/problem+json`. No perfil `prod`, OpenAPI/Swagger permanecem desabilitados e as variáveis obrigatórias ausentes causam falha rápida.

## 3. Testar manualmente o frontend no navegador

Em outra janela PowerShell, configure a URL local da API e inicie o Vite:

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd test
npm.cmd run lint
npm.cmd run typecheck
npm.cmd run build
$env:VITE_API_BASE_URL = "http://localhost:8080"
npm.cmd run dev -- --host 127.0.0.1
```

O arquivo `.env.example` registra o valor local `VITE_API_BASE_URL=http://localhost:8080`; a variável configurada no terminal evita sobrescrever qualquer `.env.local` que já exista. Abra `http://localhost:5173` no navegador:

1. Com o backend e PostgreSQL ativos, a tela deve mostrar “Seu jardim está conectado” e “Serviço conectado”. Confirme também no terminal da API `GET /api/v1/health` com `status: UP` e `service: gamified-to-do`.
2. Pare temporariamente o backend (Ctrl+C) e recarregue a página. O estado acessível “Acordando seu jardim...” deve aparecer, com até três tentativas automáticas (duas esperas: 2 e 4 segundos). Após as tentativas, deve surgir “Tentar novamente”; clique após reiniciar o backend para validar a recuperação.
3. `npm.cmd test` exercita respostas HTTP 503, contrato inválido e os limites/intervalos de repetição sem adicionar bibliotecas de teste. A indisponibilidade de rede é exercitada no navegador desligando o backend; não use dados pessoais.

Para verificar também o estado visual com HTTP 502/503, inicie este simulador local em um terceiro terminal:

```powershell
node -e 'require("node:http").createServer((req,res)=>{res.writeHead(503,{"content-type":"application/json"});res.end("{}")}).listen(8090,"127.0.0.1")'
```

Altere temporariamente a variável no terminal do frontend para `$env:VITE_API_BASE_URL = "http://localhost:8090"`, reinicie o Vite e recarregue a página; a tela deve chegar ao estado indisponível e oferecer nova tentativa. Para simular `502`, troque `503` por `502` no comando. Ao terminar, pare o simulador com Ctrl+C, restaure a variável para `http://localhost:8080` e reinicie o Vite. O simulador responde somente localmente e não grava dados.

## 4. Validar frontend

Em outro terminal PowerShell, na raiz:

```powershell
Set-Location frontend
npm.cmd ci
npm.cmd run lint
npm.cmd run typecheck
npm.cmd run build
```

**Resultado esperado**: todos os comandos passam e `frontend/dist/` é gerado. Com a API indisponível/lenta ou respondendo 502/503, a tela apresenta mensagem acessível de jardim acordando e novas tentativas com *backoff* limitado; com status `UP`, exibe a tela inicial conectada.

## 5. Validar imagem e CI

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
