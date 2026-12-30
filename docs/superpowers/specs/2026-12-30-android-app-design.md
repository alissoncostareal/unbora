# App Android do Unbora: desenho e plano

Aprovado em 30/12/2026. Substitui o app React Native de `mobile/`.

## Intenção
Indicar lugares que a pessoa ainda não conhece, em qualquer cidade, na hora de sair. Uma decisão rápida, não uma lista sem fim.

## Abordagens
1. **Android nativo em Compose, regras separadas das telas (escolhida).** Caminho mais direto. No iPhone as telas seriam refeitas.
2. Compose Multiplatform desde já. Reaproveita telas, com base mais complexa e menos nativa no iPhone.

## Telas
- **Cidade:** localização aproximada ou busca pelo nome.
- **Agora:** foto real da cidade, pergunta (P.) e resposta (R.) com um lugar aberto. Arrastar para cima troca o lugar. "Já conheço" tira o lugar das próximas indicações.
- **Régua da noite:** arrastar escolhe a hora nas próximas 12 horas. As barras mostram quantos lugares estão abertos; o trecho verde é o horário do lugar na tela.
- **Pedir:** humor, companhia e tempo, uma pergunta por tela. Devolve até três lugares com o motivo.
- **Lugar:** semana de horários, endereço, distância, rota, site, compartilhar, salvar.
- **Salvos:** lugares guardados e os já conhecidos, que podem voltar.

## Regras
- Só aparece lugar com horário legível e aberto na hora escolhida, pelo fuso da cidade, não do aparelho.
- Nenhuma foto de lugar. Imagem ilustrativa da API nunca é mostrada.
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
- [ ] Dados no aparelho: cidade, salvos, conhecidos, cache do catálogo
- [ ] Tema, ícones, título que ajusta a largura da letra, régua
- [ ] Telas e navegação
- [ ] Verificação no emulador: fluxo, sem rede, fonte grande, tela deitada, versão de release
