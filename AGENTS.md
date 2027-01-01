# Diretrizes e Regras do Projeto Unbora

## 1. Regra Absoluta: Proibição Total de Emojis (Zero Emojis)
- **NUNCA** usar emojis em nenhum lugar do projeto:
  - Respostas do assistente e mensagens.
  - Interfaces de usuário (UI): botões, títulos, badges, modais, tooltips, placeholders, notificações, inputs e rodapés.
  - Componentes frontend (`frontend`), business (`business`) e administrativo (`admin`).
  - Backend (`backend`): DTOs, logs, descrições, enums, strings de resposta e templates.
  - Documentação (`.md`), commits e comentários de código.
- **Alternativa Obrigatória**: Utilizar apenas ícones vetoriais **SVG** limpos (Lucide, Heroicons ou SVGs inline) e tipografia editorial minimalista.

## 2. Design System & Identidade Visual (home em formato de entrevista, desde 26/12/2026)
- **Fundo e cores**: fundo preto `#0b0a0a`, texto `#faf7f2`, cinza `#a8a29a`; verde `#4ade80` so para "aberto". Nada de amarelo, arco-iris ou cor vazando no fundo.
- **Estrutura da home** (`frontend/src/components/Landing.tsx`): cada secao e uma pergunta (P.) e uma resposta (R.) numa coluna de margem. O topo troca a pergunta sozinho e a resposta cita um lugar aberto agora. "Faca sua pergunta" abre o form de humor (`MoodGuide`).
- **Um estilo so no site**: toda tela usa o topo e o rodape da home (`SiteHeader.tsx`, `SiteFooter.tsx`), as cores de `index.css` e as pecas de `page.css`; entrar, cadastrar e senha usam `AccountShell.tsx`. Nao criar outro cabecalho, botao ou cor numa tela.
- **Fotos**: so fotos reais. Foto da cidade em `/locations/photo` (Pexels citando a cidade, senao Wikipedia) e pontos conhecidos em `/locations/sights` (Wikipedia por coordenada), sempre com o nome do lugar e o autor. Bares e restaurantes so tem foto quando ela vem do site do proprio lugar (`/locations/places/{id}/photo`), com o credito "Foto: site do lugar", ou quando alguem com conta a enviou pelo site e a equipe aprovou, com o primeiro nome de quem enviou; nunca usar foto de banco como se fosse um lugar citado.
- **Proibido**: pilulas e badges com cara de IA, slideshow, mockup de celular, depoimentos falsos, texto gigante, fontes infantis.
- **Tipografia**: Archivo nos titulos; Figtree no texto. Fontes hospedadas no projeto.
- **Contexto de produto**: `frontend/PRODUCT.md`; direcao da home em `frontend/.impeccable/surfaces/`.
