# ADR-0004 — Autenticação, Segurança, E-mail Transacional e Conformidade LGPD

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios V, VI, VII, VIII, XI, XII

---

## Contexto

O `gamified-to-do` atende usuárias autenticadas pela web em arquitetura *cross-origin* (`workers.dev` ou domínio próprio ↔ `onrender.com`), trata dados pessoais (e-mail, credenciais, apelido opcional e textos livres de tarefas) e, por decisão explícita do MVP, inclui **envio transacional de e-mail** (verificação de conta e redefinição de senha) e **exclusão irreversível em cascata (*hard delete*)**.

---

## Decisão

### 1. Autenticação, Senhas e Sessão Cross-Origin

- **Hash de senha:** `BCrypt` (Spring Security 7.2) calibrado inicialmente para `strength = 10` (ou `Argon2id` validado por benchmark em container 512 MB / 0.1 CPU durante `specs/002-identity-auth-lgpd`). Senhas nunca são logadas nem trafegam em query strings.
- **Access token:** JWT assinado (HS256 ou EdDSA/RS256 via **Spring Security OAuth2 Resource Server** / Nimbus nativo), **TTL de 15 minutos**, enviado no header `Authorization: Bearer <token>` e mantido **apenas em memória** no frontend (nunca em `localStorage` ou `sessionStorage`).
- **Refresh token:** token opaco aleatório (256 bits) persistido apenas como **hash SHA-256** em `identity_refresh_tokens` (`ON DELETE CASCADE`), enviado via cookie **`HttpOnly; Secure; SameSite=None; Path=/api/v1/auth`**.
  - **Rotação obrigatória:** cada `POST /api/v1/auth/refresh` invalida o token anterior e emite um novo. Reuso de token já revogado derruba toda a família de sessões daquela usuária (mitigação contra roubo de sessão).
- **Mitigação CSRF para o cookie `SameSite=None`:** validação estrita do header `Origin` contra a origem exata configurada em CORS + exigência de header customizado (ex.: `X-Requested-With: gamified-to-do`) nos endpoints de refresh/logout.
- **Verificação de e-mail e redefinição de senha:**
  - Tokens opacos (256 bits), salvos apenas como **hash SHA-256** em `identity_action_tokens` (`ON DELETE CASCADE`).
  - TTL: verificação de e-mail **24 h**; redefinição de senha **30 min**; uso único (`used_at`).
  - Resposta de "esqueci minha senha" sempre genérica (`202 Accepted`), impedindo enumeração de e-mails cadastrados.

### 2. Autorização, Borda, Erros e Rate Limiting

- **Ownership-scoped (anti-IDOR):** todo endpoint privado extrai `user_id` exclusivamente da claim `sub` do JWT validado. Qualquer `userId` em body/query/path é ignorado ou rejeitado.
- **CORS:** origem única/lista exata via variável de ambiente (`APP_ALLOWED_ORIGINS`), `allowCredentials = true`, nunca `*`.
- **Validação e erros:** `@Valid` obrigatório nos DTOs; erros padronizados via **`ProblemDetail` (RFC 9457)** com mensagens em PT-BR, sem *stack traces* nem detalhes internos de SQL.
- **Rate limiting:** instância única no Render Free → filtro/serviço em memória por IP + conta (sem Redis/dependência externa), com `429 Too Many Requests` + `Retry-After` em:
  - `/api/v1/auth/register`, `/login`, `/refresh`, `/forgot-password`, `/reset-password` e reenvio de verificação;
  - endpoints de compra e resgate em `/api/v1/shop/**`.
- **Logs e segredos:** todos os segredos (`JWT_SECRET` / chave privada, `DB_URL`, `DB_PASSWORD`, `RESEND_API_KEY`) apenas em variáveis de ambiente. Logs estruturados JSON **sem** e-mail completo, senha, JWT, cookie, corpo de tarefas ou chaves de API.

### 3. Provedor de E-mail Transacional (4º Suboperador)

- **Escolha:** **Resend Free** (plano gratuito: até **3.000 e-mails/mês**, **100 e-mails/dia**, até 3 domínios verificados).
- **Integração sem SDK extra (Princípio XI) e DIP justificado (Princípio XII):** por ser uma integração externa com substituição real entre ambientes, `identity` expõe a interface `EmailSender`, com adaptador HTTPS via `RestClient` nativo do Spring em produção e adaptador *stub* nos perfis `local`/`test`.
- **Uso estritamente transacional:** apenas verificação de e-mail e redefinição de senha (zero e-mail marketing sem opt-in separado e revogável).
- **Fallback local/testes:** em perfis `local`/`test`, um adaptador `Logging/NoOp` ou *stub* sintético impede envio real durante desenvolvimento e CI.

### 4. Privacidade e Conformidade com a LGPD (Lei nº 13.709/2018)

1. **Público e faixa etária:** MVP exclusivo para **maiores de 18 anos**, com confirmação autodeclarada obrigatória (não pré-marcada) no cadastro. Tratamento de menores exige revisão jurídica e novo ADR (art. 14 LGPD).
2. **Minimização (art. 6º, III):** coletamos apenas **e-mail**, **hash de senha** e **apelido opcional**. **Proibido** coletar nome civil, CPF, data de nascimento, endereço, telefone, gênero ou qualquer dado sensível (art. 5º, II). O foco temático "público feminino" é puramente visual/editorial.
3. **Finalidade, bases legais e consentimento:**
   - Execução de contrato (art. 7º, V): conta, autenticação, listas/tarefas, gamificação, jardim, avatar e lojas.
   - Cumprimento de obrigação legal/regulatória (art. 7º, II): registro de incidentes de segurança (art. 48 / Res. CD/ANPD nº 15/2024).
   - Consentimento (art. 7º, I): comunicações opcionais futuras (se existirem, **nunca** pré-marcadas e revogáveis a qualquer momento).
   - Todo cadastro registra `terms_version`, `privacy_version`, `accepted_at` e `age_confirmed_18_plus = true` em `identity_consent_records`.
4. **Direitos da titular (art. 18):** endpoints autenticados previstos em `specs/002-identity-auth-lgpd`:
   - `GET /api/v1/privacy/export` — exportação estruturada JSON de todos os dados da titular (agregada via SPI `UserDataPort` pelos 6 módulos).
   - `PATCH /api/v1/account/profile` — correção de apelido (e fluxo verificado para troca de e-mail se previsto em spec).
   - `PATCH /api/v1/privacy/consents` — revogação imediata de consentimentos opcionais.
   - `DELETE /api/v1/account` — **exclusão irreversível em cascata (*hard delete*)**: remove `identity_users` e, via `ON DELETE CASCADE`, apaga **listas, tarefas, subtarefas, jardins, inventários, avatar, lojas, pedidos, resgates, ledgers, chaves de idempotência, sessões e tokens** (sem histórico individualizado). Também limpa publicações pendentes de eventos (`event_publication`) ligadas à conta quando aplicável, sem manter PII.
5. **Suboperadores e transferência internacional (art. 33 / Res. CD/ANPD nº 19/2024):**

| Suboperador | Finalidade | Região / Local de Armazenamento | Expurgo / Backup Natural | Observações LGPD |
| --- | --- | --- | --- | --- |
| **Cloudflare Workers (Static Assets)** | Hospedagem estática do frontend e CDN | Rede global edge (sem PII armazenado em repouso) | Assets estáticos sem dados de usuárias | Logs de borda técnicos sob termos/DPA da Cloudflare; a aplicação não executa lógica dinâmica no Worker |
| **Render Free** | Execução do container backend (Docker) | **US East** (Estados Unidos) | Logs transitórios de runtime (sem PII) | Termos/DPA padrão do provedor; transferência internacional documentada |
| **Neon Free** | Banco PostgreSQL | **US East** (Estados Unidos) | **Instant Restore (PITR) de 6 horas** (máx. 1 GB WAL) | Após *hard delete*, dados saem do estado ativo imediatamente e expiram naturalmente da janela de 6 h |
| **Resend Free** | E-mail transacional (verificação e reset) | **Estados Unidos** (armazenamento central e logs de API) | Retenção de logs conforme política do plano Free | Fornece DPA padrão (não assina cláusulas customizadas específicas por país/ANPD); avaliar risco e alternativas caso o projeto escale para produção pública ampla |

> [!IMPORTANT]
> **Risco residual documentado:** como o **Resend Free** não oferece residência no Brasil nem assina cláusulas-padrão customizadas da ANPD, o uso no MVP limita-se ao mínimo necessário (e-mail + assunto/link transacional sem conteúdo de tarefas ou apelido sensível). Antes de escalar para grande volume comercial, recomenda-se reavaliar provedor com cláusulas-padrão compatíveis com a Res. CD/ANPD nº 19/2024 ou conta paga com controles adicionais.

6. **Resposta a incidentes (art. 48 / Res. CD/ANPD nº 15/2024):** processo formalizado em [procedimento-incidentes.md](../lgpd/procedimento-incidentes.md) com prazo geral de **3 dias úteis** (em dobro para agente de pequeno porte, Res. CD/ANPD nº 2/2022) e **retenção mínima de 5 anos** do registro operacional de incidentes (**sem PII excessivo**, separado das tabelas de usuárias).

---

## Alternativas Descartadas

- **Adiamento do envio de e-mail para pós-MVP:** descartado por escolha da usuária, que incluiu verificação/reset com provedor gratuito já no MVP.
- **JWT em `localStorage`:** vulnerável a XSS; substituído por access token em memória + refresh token em cookie `HttpOnly; Secure; SameSite=None`.
- **Soft-delete / anonimização mantendo ledgers:** descartado por escolha da usuária, que optou por *hard delete* completo em cascata sem histórico individualizado.
- **SDK oficial do Resend:** desnecessário diante do `RestClient` nativo do Spring (economia de dependência e RAM).

---

## Consequências

- **Positivas:** postura forte contra XSS/CSRF/IDOR/enumeração, exclusão LGPD completa e transparente, e zero dependência externa adicional para e-mail ou rate limiting.
- **Custos / Atenções:** requer verificação de domínio remetente no Resend (ou remetente de sandbox apenas em testes) e documentação clara na Política de Privacidade sobre transferência internacional aos EUA e janela de 6 h do Neon.
