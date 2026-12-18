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

**Decisão**: instalar e executar CLIs diretamente no runner, com versões fixas, sem plugin Maven/npm ou nova dependência de aplicação. Usar Gitleaks `v8.30.1` (`gitleaks git .`), OSV-Scanner `v2.8.0` (`osv-scanner scan source` apontando para `backend/pom.xml` e `frontend/package-lock.json`) e `npm audit --omit=dev --audit-level=high`.

**Racional**: as duas ferramentas CLI são open source e fornecem binários/releases versionados; OSV-Scanner reconhece lockfiles e manifests Maven/npm. Instalação, existência do executável e versão serão verificadas no próprio job antes da análise. `npm audit` cobre dependências de produção e o comentário requerido no workflow documentará como tratar advisory sem correção upstream.

**Alternativas consideradas**: plugins adicionados aos projetos, actions não fixadas ou scanner proprietário; descartados por contrariar a spec/Princípio XI ou reduzir reprodutibilidade.

**Fontes**:
- [Gitleaks releases](https://github.com/gitleaks/gitleaks/releases/latest) — versão mais recente consultada: `v8.30.1`.
- [OSV-Scanner releases](https://github.com/google/osv-scanner/releases/latest) — versão mais recente consultada: `v2.8.0`.
- [OSV-Scanner instalação](https://github.com/google/osv-scanner/blob/master/docs/installation.md) e [referência de scan source/lockfile](https://github.com/google/osv-scanner/blob/master/docs/scan-source.md).

## 4. Imagens Java 25 Zulu e container

**Decisão**: produzir imagem multi-stage, compilando com Maven 3.9.16/Java 25 e executando em imagem oficial Zulu Java 25 JRE disponível, com processo não-root e flags da Constituição/ADR-0005. Fixar a tag exata validada no build da feature, sem usar `latest`.

**Racional**: a imagem Zulu é mantida/distribuída oficialmente e há variantes JDK/JRE por versão; validar a tag exata no registry no momento do build evita registrar uma tag Alpine/headless que não esteja publicada. A separação build/runtime reduz a imagem e evita ferramentas de desenvolvimento no deploy.

**Alternativas consideradas**: imagem sem versão, imagem de runtime não-Zulu ou processo root; descartadas por reprodutibilidade e pelos AC-011/ADR-0005.

**Fontes**:
- [Azul Zulu Docker image tags](https://docs.azul.com/core/docker-image-tags)
- [Imagem oficial Azul Zulu no Docker Hub](https://hub.docker.com/_/azul-zulu)

## Restrições preservadas

- Nenhum plugin novo em `pom.xml` ou `package.json`.
- Nenhuma dependência adicional de aplicação; versões frontend fixadas apenas entre pacotes já aprovados no ADR-0005.
- As versões das CLIs de CI são versões de ferramentas operacionais aprovadas pela AC-012, não dependências dos projetos.
- Se a versão/tag exata deixar de estar disponível no momento da implementação, parar e registrar a alternativa oficial de mesma versão principal e impacto antes de alterar o plano ou os manifestos.
