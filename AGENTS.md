# Diretrizes e Regras do Projeto Unbora

## 1. Regra Absoluta: Proibição Total de Emojis (Zero Emojis)
- **NUNCA** usar emojis em nenhum lugar do projeto:
  - Respostas do assistente e mensagens.
  - Interfaces de usuário (UI): botões, títulos, badges, modais, tooltips, placeholders, notificações, inputs e rodapés.
  - Componentes frontend (`frontend`), business (`business`) e administrativo (`admin`).
  - Backend (`backend`): DTOs, logs, descrições, enums, strings de resposta e templates.
  - Documentação (`.md`), commits e comentários de código.
- **Alternativa Obrigatória**: Utilizar apenas ícones vetoriais **SVG** limpos (Lucide, Heroicons ou SVGs inline) e tipografia editorial minimalista.

## 2. Design System & Identidade Visual (fim de tarde, desde 25/12/2026)
- **Geometria**: cantos arredondados em tudo no site (botoes em pilula no topo) e fotos grandes de lugares. As fotos da capa e das categorias sao editaveis no admin, em Formulario do Guia.
- **Cores**: fundo `#fdf8f6`; gradiente de fim de tarde (`.dusk`: ameixa, rosa, laranja); destaque `#ffd27a`; uma cor por humor (`frontend/src/lib/moodColor.ts`).
- **Tipografia**: Bricolage Grotesque nos titulos; DM Sans no texto. Fontes hospedadas no projeto.
- **Movimento**: fotos correndo na capa, titulo que alterna o programa, cartoes que sobem na rolagem; sempre com alternativa para `prefers-reduced-motion`.
