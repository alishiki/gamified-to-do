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
$env:SPRING_PROFILES_ACTIVE = "local"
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
.\mvnw.cmd -B verify
```

`verify` executa os testes do backend contra o PostgreSQL iniciado acima.

**Resultado esperado**: build concluído; Flyway aplica `V0001__platform_event_publication.sql` no PostgreSQL real; `ModularityTests` não encontra ciclos/fronteiras inválidas; testes cobrem `/api/v1/health`, `/actuator/health`, CORS, `ProblemDetail`, segurança e contrato OpenAPI.

### Iniciar a API localmente

Na mesma janela PowerShell, ainda dentro de `backend/` e com as variáveis sintéticas do passo 1, inicie a aplicação:

```powershell
.\mvnw.cmd -B spring-boot:run
```

O comando usa o `spring-boot-maven-plugin` gerenciado pelo parent 4.2.0 e o perfil `local` configurado no projeto. Mantenha-o em execução durante a validação; pressione Ctrl+C para encerrar. A alternativa é abrir `backend/` no IntelliJ IDEA e executar `org.gamifiedtodo.GamifiedTodoApplication` com as mesmas variáveis. A API precisa estar ativa antes de validar a tela conectada.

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

## 5. Configurar e validar Cloudflare Workers Builds

No painel Cloudflare, crie o projeto **Workers Builds** conectado ao repositório GitHub `alishiki/gamified-to-do` e configure:

| Campo | Valor |
| --- | --- |
| Project name | `gamified-to-do` |
| Root directory | `/frontend` |
| Build command | `npm run build` |
| Deploy command | `npx wrangler deploy` |
| Preview command | `npx wrangler preview` |

O build command é necessário para gerar `dist/`; não o deixe vazio. Wrangler `4.176.0` está fixado em `package.json` e `package-lock.json`, então `npx` usa o CLI local instalado por `npm ci`. O arquivo `frontend/wrangler.jsonc` publica `./dist` como Static Assets e encaminha rotas SPA sem arquivo correspondente para `index.html`. `.nvmrc` fixa Node.js `24.15.0` e `packageManager` fixa npm `11.12.1`, mantendo as versões de Workers Builds alinhadas ao CI.

URLs de produção informadas pela usuária:

| Serviço | URL |
| --- | --- |
| API Render | `https://gamified-to-do-rv1u.onrender.com` |
| Frontend Workers | `https://gamified-to-do.skimpara.workers.dev` |

No ambiente de build do Cloudflare, defina `VITE_API_BASE_URL=https://gamified-to-do-rv1u.onrender.com`. Esse valor é incorporado ao JavaScript do navegador e não é segredo; não use o campo Encrypt para tratá-lo como credencial. No Render, ajuste `APP_ALLOWED_ORIGINS=https://gamified-to-do.skimpara.workers.dev` (preservando outras origens necessárias). A conta/configuração do token de deploy permanece no Cloudflare e nunca deve ser copiada para o repositório, para variáveis versionadas ou para logs.

Para validar localmente, com o diretório `frontend/` como atual:

```powershell
npm.cmd ci
npm.cmd run build
npx.cmd wrangler deploy --dry-run
```

**Resultado esperado**: Wrangler valida a configuração e prepara os arquivos de `dist/` sem publicar um deployment e sem exigir token. Não execute `wrangler deploy` como parte dessa validação local. Requisições de assets estáticos são gratuitas e ilimitadas; qualquer lógica dinâmica adicionada futuramente ao Worker terá limites de invocação do plano Workers.

**Provisionamento informado pela usuária em 2026-12-19**: backend já publicado no Render, tabelas do banco criadas no Neon e algumas variáveis de ambiente configuradas nos serviços. Este guia registra apenas as URLs públicas fornecidas e valores públicos necessários para a configuração; não contém credenciais ou segredos.

**Checagem de produção em 2026-12-19**:

- `https://gamified-to-do-rv1u.onrender.com/actuator/health` respondeu `200` com `{"status":"UP"}`. Esse endpoint verifica readiness e inclui o indicador de conexão com PostgreSQL; detalhes dos componentes são omitidos intencionalmente.
- `https://gamified-to-do-rv1u.onrender.com/api/v1/health` respondeu `200` com `{"status":"UP","service":"gamified-to-do"}`. Esse endpoint verifica apenas liveness da API, não a conexão ao banco.
- `https://gamified-to-do.skimpara.workers.dev` serviu o frontend e seu bundle contém a URL Render acima.
- A chamada à API com origem `https://gamified-to-do.skimpara.workers.dev` respondeu `403 Invalid CORS request`. Portanto, o backend está pronto com o banco, mas o navegador ainda não consegue chamar a API a partir do Worker até atualizar `APP_ALLOWED_ORIGINS` no Render. Após salvar a variável e o Render reiniciar, repita a chamada com o cabeçalho `Origin` e recarregue a página.

Comando para repetir a verificação CORS após atualizar o Render:

```powershell
curl.exe --include --header "Origin: https://gamified-to-do.skimpara.workers.dev" --header "Accept: application/json" https://gamified-to-do-rv1u.onrender.com/api/v1/health
```

**Resultado esperado após corrigir CORS**: `200`, `Access-Control-Allow-Origin: https://gamified-to-do.skimpara.workers.dev` e corpo com `status: UP`.

## 6. Validar imagem e CI

Construir a imagem a partir da raiz:

```powershell
docker build -t gamified-to-do-backend .\backend
```

**Resultado esperado**: builder `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` com Maven Wrapper 3.9.16; runtime `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23`, processo não-root, sem artefatos de desenvolvimento e flags de memória/GC definidas conforme AC-011.

Com o PostgreSQL do passo 1 ainda ativo, inicie o container em outro terminal PowerShell:

```powershell
docker run --rm --name gamified-todo-backend -p 18080:8080 `
  -e DB_HOST=host.docker.internal `
  -e DB_PORT=5432 `
  -e DB_NAME=gamifiedtodo `
  -e DB_USERNAME=gamifiedtodo `
  -e DB_PASSWORD=local-only-synthetic `
  -e APP_ALLOWED_ORIGINS=http://localhost:5173 `
  gamified-to-do-backend
```

Em uma terceira janela, valide a resposta:

```powershell
Invoke-RestMethod http://localhost:18080/api/v1/health
```

**Resultado esperado**: `status` igual a `UP` e `service` igual a `gamified-to-do`. Pare o container com Ctrl+C depois da validação; `--rm` remove somente esse container ao encerrar.

O workflow `.github/workflows/ci.yml` deve executar em pull requests para `main` e pushes em `main`: `.\mvnw -B verify` com PostgreSQL service, validações npm, verificação de Wrangler `4.176.0` e `npx wrangler deploy --dry-run`, Gitleaks e OSV-Scanner nas versões fixadas no workflow, além de `npm audit --omit=dev --audit-level=high`. Advisories altos/críticos bloqueiam o CI mesmo sem correção upstream; não há supressão automática, e exceções exigem aprovação explícita da usuária com registro do advisory e risco. O único plugin Maven declarado é o `spring-boot-maven-plugin` gerenciado pelo parent 4.2.0 e aprovado para empacotar a imagem executável. No frontend, Wrangler `4.176.0` é a dependência de desenvolvimento aprovada para Workers Builds.

## Notas de branch e limpeza

- A branch local foi renomeada para `main` sem reescrever histórico. Para definir `main` como branch padrão remota, a mantenedora deve acessar **GitHub → Settings → General → Default branch** e selecionar `main`; não fazer *force push* como parte desta feature.
- Quando terminar, pare somente o container nomeado neste guia:

```powershell
docker stop gamified-todo-postgres
docker rm gamified-todo-postgres
```
