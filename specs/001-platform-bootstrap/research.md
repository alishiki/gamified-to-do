# Pesquisa: Platform Bootstrap

## 1. Compatibilidade Spring Boot 4.2.0 e Java 25

**Decisão**: usar Java 25 e Spring Boot 4.2.0 conforme ADR-0005; usar starters oficiais com dependências gerenciadas pelo parent/BOM Boot para MVC, Security, JDBC, Flyway, Actuator e testes. Manter as dependências explícitas exatamente na lista aprovada no ADR-0005, incluindo Spring Modulith 2.2.0, PostgreSQL JDBC e springdoc 3.1.1.

**Racional**: o artefato `spring-boot-starter-flyway:4.2.0` está publicado no Maven Central e declara a relação com `spring-boot-starter-jdbc`; `spring-boot-starter-webmvc:4.2.0` também está publicado. O Java 25 corresponde ao runtime aprovado e será usado para compilar e validar com Maven Wrapper 3.9.16.

**Alternativas consideradas**: dependências externas de JDBC/OpenAPI ou versões diferentes do Boot; descartadas por redundância e por contrariar ADR-0005/Princípio XI.

**Fontes**:
- [Spring Boot Starter Flyway 4.2.0 — Maven Central](https://central.sonatype.com/artifact/org.springframework.boot/spring-boot-starter-flyway)
- [Spring Boot Starter WebMVC 4.2.0 — Maven Central](https://repo.maven.apache.org/maven2/org/springframework/boot/spring-boot-starter-webmvc/4.2.0/)

## 2. Tabela JDBC do Spring Modulith

**Decisão**: criar `event_publication` explicitamente na migration imutável `V0001__platform_event_publication.sql`, usando o schema PostgreSQL v2 do Spring Modulith 2.2.0; configurar `spring.modulith.events.jdbc.schema-initialization.enabled=false` para não delegar a criação ao startup.

**Racional**: o schema oficial da tag 2.2.0 contém `id UUID`, `listener_id`, `event_type`, `serialized_event`, datas de publicação/conclusão, status, tentativas e data de reenvio, além dos índices de hash do evento serializado e de conclusão. A migração deve refletir fielmente esse arquivo upstream para evitar divergência de contrato com o repositório JDBC.

**Alternativas consideradas**: auto-inicialização pelo Spring Modulith ou omitir a tabela; ambas contradizem a clarificação AC-003 e a nota do ADR-0002.

**Fonte**:
- [Schema PostgreSQL v2 do Spring Modulith 2.2.0](https://raw.githubusercontent.com/spring-projects/spring-modulith/2.2.0/spring-modulith-events/spring-modulith-events-jdbc/src/main/resources/org/springframework/modulith/events/jdbc/schemas/v2/schema-postgresql.sql)

## 3. Verificações CI de segredos e dependências

**Decisão**: instalar e executar CLIs diretamente no runner, com versões fixas, sem plugin Maven/npm ou nova dependência de aplicação. Usar Gitleaks `v8.30.1` (`gitleaks git .`), OSV-Scanner `v2.8.0` (`osv-scanner scan source` apontando para `backend/pom.xml` e `frontend/package-lock.json`) e `npm audit --omit=dev --audit-level=high`. Advisories de severidade alta/crítica falham o CI mesmo sem correção upstream; não há supressão automática, e o merge só pode prosseguir com exceção aprovada explicitamente pela usuária e registrada com advisory e risco.

**Racional**: as duas ferramentas CLI são open source e fornecem binários/releases versionados; OSV-Scanner reconhece lockfiles e manifests Maven/npm. Instalação, existência do executável e versão serão verificadas no próprio job antes da análise. `npm audit` cobre dependências de produção; a política de falha explícita evita que uma vulnerabilidade sem correção upstream seja ignorada silenciosamente.

**Alternativas consideradas**: plugins adicionados aos projetos, actions não fixadas ou scanner proprietário; descartados por contrariar a spec/Princípio XI ou reduzir reprodutibilidade.

**Fontes**:
- [Gitleaks releases](https://github.com/gitleaks/gitleaks/releases/latest) — versão mais recente consultada: `v8.30.1`.
- [OSV-Scanner releases](https://github.com/google/osv-scanner/releases/latest) — versão mais recente consultada: `v2.8.0`.
- [OSV-Scanner instalação](https://github.com/google/osv-scanner/blob/master/docs/installation.md) e [referência de scan source/lockfile](https://github.com/google/osv-scanner/blob/master/docs/scan-source.md).

## 4. Imagens Java 25 Zulu e container

**Decisão**: produzir imagem multi-stage usando `azul-zulu:25.38-25.0.5-jdk-headless-alpine3.23` como builder e `azul-zulu:25.38-25.0.5-jre-headless-alpine3.23` como runtime oficial; executar Maven Wrapper 3.9.16 no builder, com processo não-root e flags da Constituição/ADR-0005. As tags específicas foram verificadas na documentação oficial Azul em 2026-12-18; não usar aliases mutáveis como `latest` ou `25`.

**Racional**: a documentação oficial lista as tags JDK/JRE headless para Alpine 3.23 e Java 25, incluindo a atualização `25.38-25.0.5`. A separação build/runtime reduz a imagem e evita ferramentas de desenvolvimento no deploy; o Maven Wrapper mantém Maven 3.9.16 sem depender de uma imagem Maven com outro runtime.

**Alternativas consideradas**: imagem sem versão, imagem de runtime não-Zulu ou processo root; descartadas por reprodutibilidade e pelos AC-011/ADR-0005.

**Fontes**:
- [Azul Zulu Docker image tags](https://docs.azul.com/core/docker-image-tags)
- [Imagem oficial Azul Zulu no Docker Hub](https://hub.docker.com/_/azul-zulu)
- [Imagem oficial Maven no Docker Hub](https://hub.docker.com/_/maven) — a imagem Maven atual usa outra versão do Maven; por isso o builder Zulu executa o wrapper aprovado.

## 5. Resposta ProblemDetail para readiness do Actuator

**Decisão**: preservar o `HealthEndpoint` e seus indicadores (incluindo PostgreSQL), mas excluir sua exposição HTTP nativa com `management.endpoints.web.exposure.exclude=health`, expor somente `health` via JMX local e manter `management.endpoint.health.show-details=never`. No Spring Boot 4.2, a criação automática do `HealthEndpoint` depende de ele estar disponível em ao menos um tipo de exposição; habilitar JMX apenas para `health` mantém a agregação sem publicar o endpoint HTTP nativo. Um controller MVC em `/actuator/health` consulta a agregação `HealthEndpoint`: retorna `200` com apenas `status: UP` quando saudável e, para qualquer estado não `UP`, constrói o `ProblemDetail` `503` via o formatador compartilhado de `shared.web`.

**Racional**: o `HealthEndpoint` fornece um `HealthDescriptor`; a extensão web padrão retorna `WebEndpointResponse<HealthDescriptor>`, cujo corpo é a representação própria de health do Actuator. Um estado DOWN é uma resposta normal do endpoint, não uma exceção para `@RestControllerAdvice` tratar. `HttpCodeStatusMapper` mapeia status de saúde para códigos HTTP, mas não substitui o corpo da resposta. O adaptador MVC mantém os checks do Actuator e permite cumprir explicitamente o contrato RFC 9457 sem dependências adicionais, expondo somente o status agregado e sem detalhes dos componentes.

**Alternativas consideradas**: esperar que `@RestControllerAdvice` intercepte o `503` nativo ou configurar apenas o mapeamento de status; nenhuma converte o corpo do Actuator para `ProblemDetail`. Expor `health` também por HTTP para satisfazer a condição de criação do endpoint gera conflito com o adaptador MVC; JMX restrito a `health` satisfaz a condição sem abrir uma rota HTTP adicional. Criar uma extensão web customizada para o endpoint introduziria acoplamento ao contrato de extensão e serialização do Actuator sem benefício frente ao adaptador MVC.

**Fontes oficiais Spring Boot 4.2**:
- [Endpoints Actuator — exposição HTTP](https://docs.spring.io/spring-boot/4.2/reference/actuator/endpoints.html): controlar a exposição separadamente do endpoint e excluir a exposição HTTP nativa.
- [HealthEndpoint Javadoc](https://docs.spring.io/spring-boot/4.2/api/java/org/springframework/boot/health/actuate/endpoint/HealthEndpoint.html): agregação de saúde do Actuator e retorno `HealthDescriptor`.
- [HealthEndpointWebExtension Javadoc](https://docs.spring.io/spring-boot/4.2/api/java/org/springframework/boot/health/actuate/endpoint/HealthEndpointWebExtension.html): resposta web padrão `WebEndpointResponse<HealthDescriptor>`.

## Restrições preservadas

- Nenhum plugin novo em `pom.xml` ou `package.json`.
- Nenhuma dependência adicional de aplicação; as versões frontend exatas aprovadas e suas licenças estão registradas no ADR-0005.
- As versões das CLIs de CI são versões de ferramentas operacionais aprovadas pela AC-012, não dependências dos projetos.
- Se alguma tag exata deixar de estar disponível no momento da implementação, parar e registrar a alternativa oficial e seu impacto antes de alterar o plano ou o Dockerfile.
