# Política de Privacidade e Termos de Uso — Rascunho (`v1.0.0`)

**Status:** Rascunho fundacional para revisão antes do lançamento público  
**Versão:** `1.0.0`  
**Data:** 2026-12-18  
**Aplicação:** `gamified-to-do` (Jardim de Tarefas)  
**Base legal principal:** Lei nº 13.709/2018 (LGPD)

> [!NOTE]
> Este documento é um **rascunho técnico de produto** alinhado à Constituição v1.2.0 e ao [ADR-0004](../adr/0004-autenticacao-seguranca-e-lgpd.md). Antes de abrir o serviço publicamente em produção comercial, recomenda-se revisão por profissional jurídico (e preenchimento dos dados oficiais de identificação e contato do controlador).

---

## 1. Quem Somos e Público-Alvo

- **Serviço:** Jardim de Tarefas (`gamified-to-do`), aplicação web de lista de tarefas gamificada com foco em bem-estar e gamificação saudável.
- **Contato de privacidade (Encarregado / DPO ou canal equivalente):** `<definir antes do deploy público, ex.: privacidade@exemplo-sintetico.test>`
- **Público-alvo:** serviço destinado exclusivamente a **pessoas maiores de 18 anos**, mediante confirmação autodeclarada no cadastro. Não coletamos intencionalmente dados de crianças ou adolescentes.

---

## 2. Quais Dados Coletamos (Minimização)

Coletamos apenas o estritamente necessário para o funcionamento do aplicativo:

| Dado | Finalidade | Base Legal (LGPD) |
| --- | --- | --- |
| E-mail | Identificação da conta, login, verificação de cadastro e redefinição de senha | Execução de contrato (art. 7º, V) |
| Hash criptográfico da senha | Autenticação segura (nunca armazenamos senha em texto puro) | Execução de contrato (art. 7º, V) |
| Apelido opcional | Saudação personalizada na interface (não precisa ser nome civil) | Execução de contrato (art. 7º, V) |
| Registro de aceite (versão de Termos/Política, confirmação 18+, data/hora) | Prova de transparência e conformidade | Cumprimento de obrigação legal / exercício regular (art. 7º, II e VI) |
| Listas, tarefas, subtarefas, progresso, jardim, avatar, compras e recompensas de dopamina | Funcionamento central do serviço e histórico pessoal | Execução de contrato (art. 7º, V) |
| Preferências opcionais de comunicação (se ativadas futuramente) | Envio de novidades/comunicações opcionais (nunca pré-marcadas e revogáveis) | Consentimento (art. 7º, I) |

**O que NÃO coletamos:** nome civil obrigatório, CPF, data de nascimento, gênero, telefone, endereço, biometria, saúde, religião ou rastreadores de publicidade de terceiros.

---

## 3. Como Usamos Cookies e Tokens

- O **access token** (JWT de 15 min) fica apenas em **memória** do navegador (não é salvo em `localStorage`).
- Utilizamos **um cookie estritamente necessário** (`HttpOnly; Secure; SameSite=None`) para manter sua sessão autenticada via *refresh token* rotativo. Não utilizamos cookies de publicidade ou analytics de terceiros.

---

## 4. Suboperadores e Transferência Internacional (art. 33 LGPD)

Para operar a aplicação em infraestrutura de nuvem gratuita, utilizamos os suboperadores abaixo. Todos armazenam ou processam dados técnicos fora do Brasil (principalmente nos **Estados Unidos**):

| Suboperador | Papel | Localização | Prazo natural em backups/logs |
| --- | --- | --- | --- |
| **Cloudflare Workers (Static Assets)** | Entrega estática da interface web (sem dados de conta armazenados em repouso nem lógica dinâmica no Worker) | Rede global (edge/CDN) | Logs técnicos transitórios |
| **Render** | Execução da API backend em container | Estados Unidos (`US East`) | Logs operacionais transitórios sem PII |
| **Neon** | Banco de dados PostgreSQL | Estados Unidos (`US East`) | **Instant Restore (PITR) de 6 horas** (expurgo natural) |
| **Resend** | Envio de e-mails transacionais (verificação de conta e redefinição de senha) | Estados Unidos | Retenção de metadados/logs conforme política do provedor |

Salvaguardas adotadas: criptografia em trânsito (HTTPS/TLS), senhas com hash forte, tokens com hash SHA-256, isolamento estrito por `user_id`, minimização do conteúdo enviado por e-mail (sem títulos de tarefas ou dados extras) e DPAs padrão dos provedores. *(Atenção: o Resend Free utiliza DPA padrão internacional e não assina aditivos customizados por país; esse risco é acompanhado para reavaliação antes de escala pública ampla.)*

---

## 5. Seus Direitos (art. 18 LGPD)

A qualquer momento, dentro da área autenticada de privacidade, você pode:

1. **Acessar e exportar seus dados** em formato JSON (`GET /api/v1/privacy/export`).
2. **Corrigir** dados cadastrais (`PATCH /api/v1/account/profile`).
3. **Revogar consentimentos opcionais** (`PATCH /api/v1/privacy/consents`).
4. **Excluir sua conta permanentemente** (`DELETE /api/v1/account`): realiza **exclusão irreversível em cascata (*hard delete*)** de todos os registros vinculados à conta (usuária, sessões, tokens, listas, tarefas, subtarefas, progresso, ledgers, jardim, avatar, pedidos e recompensas). No banco ativo a remoção é imediata; em backups automáticos do provedor (*Instant Restore* do Neon Free), os dados expiram naturalmente em até **6 horas**.

---

## 6. Segurança e Incidentes

Adotamos boas práticas técnicas e administrativas compatíveis com o porte do projeto. Em caso de incidente de segurança com risco ou dano relevante, seguiremos nosso [Procedimento de Resposta a Incidentes](./procedimento-incidentes.md), comunicando a ANPD e as titulares afetadas nos prazos da Resolução CD/ANPD nº 15/2024.
