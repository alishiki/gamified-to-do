# Procedimento de Resposta a Incidentes de Segurança (LGPD)

**Versão:** `1.0.0`  
**Data:** 2026-12-18  
**Referências legais:** LGPD art. 48 · Resolução CD/ANPD nº 15/2024 · Resolução CD/ANPD nº 2/2022 (agentes de pequeno porte)  
**Constituição:** Princípio VII

---

## 1. Objetivo

Estabelecer o passo a passo operacional para detectar, conter, avaliar, registrar e (quando aplicável) comunicar incidentes de segurança envolvendo dados pessoais no `gamified-to-do`, mantendo **registros auditáveis sem PII excessivo por no mínimo 5 anos**.

---

## 2. Etapas de Resposta

```mermaid
flowchart LR
    A["1. Deteccao e Triagem"] --> B["2. Contencao e Preservacao"]
    B --> C["3. Avaliacao de Risco Relevante"]
    C -->|"Risco ou dano relevante"| D["4. Notificacao ANPD e Titulares"]
    C -->|"Sem risco relevante"| E["5. Registro Interno (5 anos)"]
    D --> E
    E --> F["6. Licoes Aprendidas e ADR/Correcao"]
```

### Etapa 1 — Detecção e Triagem (imediata)
- Fontes: alertas de falha em `ci.yml`, logs estruturados no Render (picos de 401/403/429/500), avisos de segurança do GitHub/Dependabot, avisos do Neon/Cloudflare/Resend ou relato da titular.
- Abrir registro interno com ID único (`INC-YYYY-NNN`), data/hora da ciência (UTC) e descrição objetiva — **sem** colar e-mails reais, senhas, tokens ou conteúdo de tarefas.

### Etapa 2 — Contenção e Preservação
- Revogar/rotacionar imediatamente segredos comprometidos (`JWT_SECRET`, credenciais do Neon, `RESEND_API_KEY`).
- Invalidar sessões ativas em `identity_refresh_tokens` se houver suspeita de sequestro de sessão.
- Restringir tráfego/CORS ou colocar a API em manutenção se a vulnerabilidade permanecer aberta.
- Preservar evidências mínimas necessárias (contagens, timestamps, rotas afetadas, versões de commit/deploy), sem armazenar dumps desnecessários com PII.

### Etapa 3 — Avaliação de Risco ou Dano Relevante
Avaliar conforme critérios da Res. CD/ANPD nº 15/2024:
- Houve acesso não autorizado, perda, alteração, destruição ou vazamento de dados pessoais?
- Quais categorias foram afetadas (e-mail, hash de senha, texto livre de tarefas)?
- Quantidade estimada de titulares impactadas e medidas técnicas prévias (ex.: senhas com hash forte, tokens com SHA-256).
- Probabilidade de dano material ou moral significativo.

### Etapa 4 — Comunicação (se houver risco ou dano relevante)
- **Prazo geral:** **3 dias úteis** contados do conhecimento de que o incidente afetou dados pessoais (Res. CD/ANPD nº 15/2024).
- **Agente de pequeno porte (Res. CD/ANPD nº 2/2022):** prazo contado **em dobro** (6 dias úteis), caso o controlador se enquadre formalmente na definição legal.
- **Canais:**
  - **ANPD:** via sistema oficial da Autoridade Nacional de Proteção de Dados, informando natureza dos dados, quantidade estimada de titulares, medidas técnicas adotadas, riscos, motivo de eventual atraso e ações de mitigação.
  - **Titulares afetadas:** comunicação direta, clara e acessível (e-mail transacional ou aviso destacado na plataforma), explicando o ocorrido, recomendações práticas (ex.: troca de senha) e canal de contato.

### Etapa 5 — Retenção Mínima de 5 Anos (sem PII excessivo)
- Manter o registro formal do incidente por **no mínimo 5 anos** a partir da data do registro, contendo apenas: ID, datas de ciência/encerramento, causa raiz, categorias afetadas, contagem agregada, avaliação de risco, status de notificação e ações corretivas.
- **Separação de tabelas de usuárias:** esse registro operacional **não** deve armazenar listas de e-mails ou textos de tarefas; portanto, continua intacto mesmo após eventual *hard delete* de contas individuais (LGPD art. 18).

### Etapa 6 — Correção e Prevenção
- Corrigir a falha via nova spec/PR com teste de regressão (`AC-*`).
- Atualizar `docs/adr/`, `README.md` e este documento se o fluxo operacional mudar.

---

## 3. Modelo de Registro (Sem PII — Template)

| Campo | Valor (preencher com dados operacionais não pessoais) |
| --- | --- |
| `incident_id` | `INC-YYYY-NNN` |
| `detected_at_utc` | `YYYY-MM-DDTHH:MM:SSZ` |
| `contained_at_utc` | `YYYY-MM-DDTHH:MM:SSZ` |
| `affected_components` | ex.: `backend / identity / render` |
| `data_categories` | ex.: `email_count`, `free_text_tasks` (sem valores reais) |
| `estimated_subjects` | número inteiro agregado |
| `relevant_risk` | `sim` / `nao` (justificativa objetiva) |
| `anpd_notified_at` | `N/A` ou `YYYY-MM-DD` |
| `subjects_notified_at` | `N/A` ou `YYYY-MM-DD` |
| `remediation_pr_or_adr` | link interno do commit/PR/ADR |
| `retain_until` | `+5 anos` a partir do registro |
