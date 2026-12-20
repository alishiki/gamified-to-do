# ADR-0006 — Assets 2D SVG em Camadas, JSON no Banco e Interações Determinísticas

**Status:** Accepted  
**Data:** 2026-12-18  
**Decisores:** Usuária (product owner) + refinamento SDD (Gemini/Antigravity)  
**Constituição:** Princípios I, III, IV, IX

---

## Contexto

O produto oferece:
1. Um **Jardim de Tarefas 2D** progressivo onde plantas compradas/iniciais crescem e exibem frases vitoriosas.
2. Uma **personagem personalizável 2D** (tom de pele, cabelo, acessórios, maquiagem e roupas) que interage com a usuária refletindo o progresso do jardim e das tarefas.

Para respeitar os limites do **Neon Free** (5 GB *egress*/mês) e **Render Free** (512 MB RAM), nenhum binário de imagem ou SVG deve trafegar pelo banco ou backend.

---

## Decisão

1. **Armazenamento estático no Cloudflare Workers:**
   - Todos os SVGs modulares vivem em `frontend/public/assets/`:
     - `avatar/{layer}/{item_slug}.svg` (ex.: `skin/`, `hair_back/`, `eyes/`, `makeup/`, `outfit/`, `hair_front/`, `accessory/`).
     - `garden/plots/` e `garden/plants/{plant_slug}/{stage}.svg` (`seed`, `sprout`, `budding`, `bloomed`).
   - Servidos como *Static Assets* imutáveis a partir de `frontend/dist`, com cache edge e fallback SPA configurados em `frontend/wrangler.jsonc` (requisições de assets gratuitas e ilimitadas, zero *egress* do banco).

2. **Estado leve em JSONB no PostgreSQL (apenas identificadores/slugs):**
   - **Avatar (`avatar_profiles.appearance_json`):**
     ```json
     {
       "skinTone": "skin_warm_02",
       "hairStyle": "hair_bob_01",
       "hairColor": "hair_color_chestnut",
       "makeup": "makeup_natural_01",
       "outfit": "outfit_casual_lavender",
       "accessory": null
     }
     ```
     O backend valida cada slug contra o catálogo e contra `avatar_unlocked_items` da usuária (nunca aceita URL, SVG arbitrário ou item não desbloqueado — anti-XSS e *server-authoritative*).
   - **Jardim (`garden_plots`):** linhas por slot (`slot_index`, `plant_catalog_id`, `planted_at`, `accelerated_seconds`) — o backend calcula `growthStage` (`seed` | `sprout` | `budding` | `bloomed`), `progressPercent` e retorna `victoryPhrase` em PT-BR diretamente da espécie catalogada.

3. **Ordem determinística de renderização das camadas SVG (Avatar):**
   1. Fundo suave / moldura
   2. `hair_back`
   3. `skin` (corpo e rosto)
   4. `outfit`
   5. `eyes` + `makeup` (blush, batom, sombra)
   6. `hair_front`
   7. `accessory` (brincos, tiara, óculos, laço)

4. **Interações e falas contextuais determinísticas (zero LLM em runtime):**
   - O backend (ou o mapa estático no frontend guiado pelos dados vindos da API) seleciona uma **pose/expressão** (`happy`, `proud`, `encouraging`, `relaxed`) e uma **frase acolhedora em PT-BR** com base em regras simples sobre o estado atual:
     - Há planta recém-florida → `"Olha como seu jardim floresceu! Você deu seu melhor!"`
     - Lista concluída recentemente → `"Que conquista! Que tal visitar a Loja de Dopamina?"`
     - Tarefas pendentes, zero concluídas hoje → `"Um passinho de cada vez — cada subtarefa já conta!"`
     - Nenhuma tarefa criada ainda → `"Vamos semear sua primeira lista de tarefas?"`
   - **Zero tom punitivo** (Princípio IX) e **zero custo de API externa / vazamento de dados para IA em runtime** (Princípio VII).

5. **Segurança e acessibilidade:**
   - Proibido upload ou injeção de SVG enviado pela usuária (previne XSS armazenado).
   - Todos os componentes SVG possuem `role="img"` e `aria-label` descritivo em PT-BR (ex.: *"Girassol no estágio broto — frase: Você deu seu melhor!"*).

---

## Alternativas Descartadas

- **Canvas/WebGL/engines de jogo (Phaser, PixiJS):** aumento de bundle, acessibilidade reduzida e violação do Princípio IV.
- **Armazenar imagens/SVGs em BLOB no Neon Free:** estoura facilmente 1 GB de armazenamento e 5 GB de *egress*/mês.
- **Falas geradas por LLM em runtime:** custo imprevisível, latência extra e risco LGPD de envio de contexto da usuária a terceiros.

---

## Consequências

- **Positivas:** payload REST minúsculo (< 1 KB por avatar/jardim), renderização instantânea e nítida em qualquer tela, total segurança contra XSS e facilidade de adicionar novos cosméticos/plantas sem migração estrutural complexa.
- **Custos / Atenções:** exige manter sincronizado o conjunto de slugs entre o catálogo seed do backend (Flyway) e os arquivos SVG em `frontend/public/assets/` (validável por teste simples na spec `005`/`006`).
