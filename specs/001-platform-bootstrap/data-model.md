# Modelo de Dados: Platform Bootstrap

Esta feature não introduz entidades de negócio. O único objeto persistido é a tabela técnica de publicações do Spring Modulith JDBC, necessária ao registro transacional de eventos.

## `event_publication`

**Proprietário**: infraestrutura Spring Modulith JDBC.  
**Criação**: migration Flyway imutável `V0001__platform_event_publication.sql`.  
**Inicialização automática**: desabilitada por `spring.modulith.events.jdbc.schema-initialization.enabled=false`.

| Campo | Tipo PostgreSQL | Nulabilidade / Regra |
|---|---|---|
| `id` | `UUID` | `NOT NULL`, chave primária |
| `listener_id` | `TEXT` | `NOT NULL` |
| `event_type` | `TEXT` | `NOT NULL` |
| `serialized_event` | `TEXT` | `NOT NULL`; payload sem dados pessoais |
| `publication_date` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` |
| `completion_date` | `TIMESTAMP WITH TIME ZONE` | anulável |
| `status` | `TEXT` | anulável |
| `completion_attempts` | `INT` | anulável |
| `last_resubmission_date` | `TIMESTAMP WITH TIME ZONE` | anulável |

**Índices**:
- Índice hash `event_publication_serialized_event_hash_idx` em `serialized_event`.
- Índice `event_publication_by_completion_date_idx` em `completion_date`.

**Relacionamentos**: nenhum relacionamento com tabelas de negócio nesta feature. Nenhuma tabela de negócio deve ser criada.

**Validação de payload**: não serializar e-mail, nome, título de tarefa ou outro dado pessoal. Eventos persistidos devem conter apenas IDs e atributos de domínio permitidos, conforme ADR-0002.

**Fonte normativa do DDL**: [schema-postgresql.sql do Spring Modulith 2.2.0](https://raw.githubusercontent.com/spring-projects/spring-modulith/2.2.0/spring-modulith-events/spring-modulith-events-jdbc/src/main/resources/org/springframework/modulith/events/jdbc/schemas/v2/schema-postgresql.sql). A migration deve ser comparada com esse schema e validada durante a inicialização/testes de integração contra PostgreSQL real.
