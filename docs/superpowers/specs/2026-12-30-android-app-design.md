# App Android do Unbora: desenho e plano

Aprovado em 30/12/2026. Substitui o app React Native de `mobile/`.

## Intenção
Indicar lugares que a pessoa ainda não conhece, em qualquer cidade, na hora de sair. Uma decisão rápida, não uma lista sem fim.

## Mudança em 30/12/2026
O dono testou a primeira versão e recusou a tela com foto fixa e um lugar por vez (P. e R.). Entrou a tela "Início" que rola, com cartões por tipo de lugar. O trecho verde da régua saiu; o horário do lugar aparece desenhado na tela dele.

## Mudança em 31/12/2026
O dono aprovou a tela de cidade e pediu o resto neutro, "como uma rede social", com cada função visível, para quem mora e para quem viaja. As telas de uso ficaram claras, em branco, cinza e preto; cor só nas fotos. A tela única virou quatro áreas.

O app chama de volta com novidade real, sem truque: ordem que muda todo dia, bairro do dia, lugares e bairros já conhecidos. Nada de sequência de dias, contagem inventada ou urgência falsa.

## Abordagens
1. **Android nativo em Compose, regras separadas das telas (escolhida).** Caminho mais direto. No iPhone as telas seriam refeitas.
2. Compose Multiplatform desde já. Reaproveita telas, com base mais complexa e menos nativa no iPhone.

## Telas
- **Cidade:** parede de fotos reais de cidades, busca pelo nome ou localização aproximada.
- **Início:** feed do que está aberto, com as ações Salvar, Já fui, Enviar e Rota sempre com nome. "Moro aqui" mostra lugares e bairros novos para a pessoa; "De passagem" começa pelos pontos conhecidos e pela cozinha da região. A escolha vale por cidade. Puxar a tela embaralha. À noite, parques e praias vão para o fim.
- **Explorar:** busca por nome, tipo ou bairro (feita no aparelho), régua da hora, filtro por tipo e a lista inteira.
- **Régua da hora:** arrastar escolhe a hora nas próximas 12 horas. As barras mostram quantos lugares estão abertos.
- **Pedir:** humor, companhia e tempo, uma pergunta por tela. Devolve até três lugares com o motivo.
- **Lugar:** semana de horários, endereço, distância, rota, site, compartilhar, salvar.
- **Você:** quantos lugares e bairros da cidade já conhece, o que guardou para ir e onde já foi.

## Regras
- "Aberto" só com horário legível, pelo fuso da cidade, não do aparelho. Lugar sem horário aparece depois, dizendo isso.
- Foto de lugar só do site do próprio lugar, com crédito. Imagem ilustrativa da API nunca é mostrada.
- O motivo só cita dado real: tipo, horário, distância.
- O "Pedir" escolhe no aparelho. `/api/recommendations` levou 23,7 s no teste, sem motivo nem horário.
- Localização aproximada, pedida só por toque. A distância é calculada no aparelho.
- Cache do catálogo por cidade. Com cache, o app abre sem rede.
- Sem conta, sem eventos, sem emojis. Verde só para "aberto". Crédito das fotos e do OpenStreetMap.

## Base
- `core/`: Kotlin puro (horários, fuso, baralho, indicação, API), com testes.
- `app/`: Compose, Material 3, DataStore, Coil. `com.unbora.app`, Android 8 ou mais novo.

## Plano
- [x] Núcleo com testes: horários, fuso, baralho, indicação, API
- [x] Dados no aparelho: cidade, salvos, conhecidos, cache do catálogo
- [x] Tema, ícones, título que ajusta a largura da letra, régua
- [x] Telas e navegação
- [x] Verificação no emulador: fluxo, sem rede, fonte grande, tela deitada, versão de release
