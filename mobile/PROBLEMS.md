# Onde continuar: app Android do Unbora

Atualizado em 30/12/2026. Leia antes `AGENTS.md` (raiz) e `docs/superpowers/specs/2026-12-30-android-app-design.md`, que tem o desenho aprovado. Não é preciso aprovar de novo.

## Estado
- O app React Native saiu. O código antigo está no git, no commit `ce3ac88`, em `mobile/`.
- `core/` está escrito: horários, fuso, baralho, indicação e cliente da API, com testes.
- `app/` só tem as fontes em `src/main/res/font/`. Falta `app/build.gradle.kts` e todo o código. O app ainda não abre.

## Problemas abertos
1. **`app/` não tem código.** É o próximo trabalho. O núcleo passou nos 24 testes em 30/12/2026.
2. **Rede lenta no Mac.** A primeira consulta de DNS levou até 13 s e o Gradle desistiu com "Plugin was not found", embora o plugin exista. Aquecer com `curl -sI` em repo1.maven.org, dl.google.com, plugins.gradle.org e repo.maven.apache.org antes de compilar.
3. **Pouca memória no Mac (8 GB, swap quase cheio).** Não compilar com o emulador aberto.
4. **`POST /api/recommendations` não serve para o "Pedir".** Levou 23,7 s, com motivo genérico, imagem ilustrativa e sem horário. A escolha é feita no aparelho por `Advisor`.
5. **Cidade nova começa vazia.** `/locations/places` devolve `[]` enquanto importa. Lisboa voltou vazia na primeira chamada e com lugares minutos depois. O app precisa mostrar que está preparando a cidade e tentar de novo.
6. **`/locations/places` devolve no máximo 50 lugares por busca.** Juntar várias buscas: vazia, `bar`, `cafe`, `restaurante`, `museu`, `cultura`, `cinema`, `parque`, `praia`, `sorvete`, `balada`.
7. **`/events` só mostrou eventos de exemplo já passados** nos itens conferidos. Fica fora desta versão.
8. **iPhone sem app** até a próxima etapa.

## Tarefas fora do app
1. **Imagens de `/events` pelo proxy da API.** Hoje `imageUrl` sai como foi gravado. Devolver sempre `/api/media/p/{id}`, como as recomendações já fazem com `PlacePhotoLinkService`, e tratar também os eventos já salvos no banco. Pontos: `EventsService.java` (perto da linha 51), `RealEventSyncService.java:141`, `InstagramEventService.java:153`. Teste: nenhuma resposta pública contém `places.googleapis.com`. O site (`mediaUrl` em `frontend/src/lib/api.ts`) já aceita esse caminho.
2. **Credencial do Google Places, feito pelo dono no Google Cloud.** Depois da tarefa 1 publicada: trocar a chave, restringir a nova ao IP da VPS e à Places API, e definir limite diário. Restrição por domínio não serve para chamadas feitas pelo servidor. Atualizar o secret `GOOGLE_PLACES_API_KEY` do environment `production`.
3. **`catalog/target` está versionado.** Os `.class` mudam a cada compilação e sujam o git. Tirar do índice com `git rm -r --cached catalog/target` e incluir no `.gitignore`.

## Git
- O trabalho está na branch `feat/android-app`, criada a partir de `main`. Ainda não há pull request.
- Push em `main` publica em produção. Não enviar direto para lá.
- Não commitar os `.class` de `catalog/target` junto com o app.
- O repositório é público: nunca escrever chave, senha ou token em arquivo, commit ou PR.

## Próximos passos
1. Rodar `./gradlew :core:test` para confirmar que o ambiente funciona.
2. Criar `app/build.gradle.kts`: `com.unbora.app`, minSdk 26, compileSdk 37, targetSdk 36, R8 no release. As versões já estão em `gradle/libs.versions.toml`.
3. Dados no aparelho: cidade, salvos e conhecidos em DataStore; catálogo em arquivo por cidade.
4. Tema escuro, ícones vetoriais e título que ajusta a largura da letra (eixo `wdth` da Archivo, de 62 a 125).
5. Régua da noite: arrasto horizontal, vibração por passo, trecho verde no horário do lugar, uso por leitor de tela.
6. Telas: Cidade, Agora, Pedir, Lugar e Salvos, com a barra de navegação do Material.
7. Ícone novo: o antigo era o padrão do Expo.
8. Fotos da Wikipedia: enviar um `User-Agent` próprio no Coil e usar `CityPhoto.phoneImage` (1280 px). Sem foto, a tela precisa funcionar só com texto.
9. Verificar no emulador `Galaxy_S23`: fluxo completo, sem rede, fonte grande, tela deitada e versão de release.

## Decisões que não mudam
- Só mostrar lugar aberto na hora escolhida, no fuso da cidade. Horário que não dá para ler fica fora.
- Nenhuma foto de lugar. Só a foto real da cidade, com crédito. Crédito também ao OpenStreetMap.
- Verde só para "aberto". Sem emojis.
- Localização aproximada, pedida só por toque.
- Sem conta nesta versão.
