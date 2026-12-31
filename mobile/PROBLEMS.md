# Onde continuar: app Android do Unbora

Atualizado em 30/12/2026. Leia antes `AGENTS.md` (raiz) e `docs/superpowers/specs/2026-12-30-android-app-design.md`, que tem o desenho aprovado. Não é preciso aprovar de novo.

## Estado
- O app React Native saiu. O código antigo está no git, no commit `ce3ac88`, em `mobile/`.
- `core/` tem horários, fuso, baralho, indicação, busca de cidade, junção do catálogo e cliente da API, com testes.
- `app/` tem todas as telas e compila em debug e release. Verificado no emulador (Android 16) com a versão de release: fluxo completo, sem rede, cidade nova, fonte em 200% e tela deitada.

## Problemas abertos
1. **Rede que perde consultas de DNS.** Aconteceu no Mac e no Windows. No app, `PatientDns` repete a consulta e a busca de cidade mostra na hora as de `KnownCities`. No Gradle, se aparecer "Plugin was not found" ou "Failed to install SDK", basta repetir.
2. **Pouca memória no Mac (8 GB).** Não compilar com o emulador aberto.
3. **`POST /api/recommendations` não serve para o "Pedir".** Levou 23,7 s, sem motivo nem horário. A escolha é feita no aparelho por `Advisor`.
4. **Cidade nova começa vazia.** Resolvido no app: `CatalogLoader` avisa que está preparando e tenta de novo a cada 15 s, por cerca de 5 minutos.
5. **`/locations/places` devolve no máximo 50 lugares por busca.** Resolvido no app: `CatalogLoader` junta 11 buscas.
6. **`/events` só mostrou eventos de exemplo já passados.** Fica fora desta versão.
7. **iPhone sem app** até a próxima etapa.
8. **Foto só de parte dos lugares.** A API procura a foto no site do próprio lugar quando alguém o vê, sem serviço pago. Em Fortaleza, isso cobre 40 dos 550 lugares com horário. Alguns sites usam cartaz de promoção no lugar da foto. Os outros lugares usam a cor e o desenho do tipo.
9. **Falta testar** com leitor de tela e em aparelho real (vibração da régua).

## Tarefas fora do app
1. **Imagens de `/events` pelo proxy da API.** Feito no código, falta publicar. `EventsService.toRecord` troca a URL na saída, o que cobre também os eventos já salvos.
2. **Credencial do Google Places, feito pelo dono no Google Cloud.** Depois da tarefa 1 publicada: trocar a chave, restringir a nova ao IP da VPS e à Places API, e definir limite diário. Atualizar o secret `GOOGLE_PLACES_API_KEY` do environment `production`. As URLs salvas passam a usar a chave nova sozinhas.
3. **Assinatura para a Play Store.** Criar `keystore.properties` em `mobile/` (fora do git) com `storeFile`, `storePassword`, `keyAlias` e `keyPassword`. Sem ele a release sai sem assinatura.

## Git
- O trabalho está na branch `feat/android-app`, criada a partir de `main`, com pull request aberto para ela.
- Push em `main` publica em produção. Não enviar direto para lá.
- O repositório é público: nunca escrever chave, senha ou token em arquivo, commit ou PR.

## Decisões que não mudam
- Só mostrar lugar aberto na hora escolhida, no fuso da cidade. Horário que não dá para ler fica fora.
- Nunca usar foto que não seja do próprio lugar. Fotos reais da cidade e de pontos conhecidos, sempre com crédito. Crédito também ao OpenStreetMap.
- Verde só para "aberto". Sem emojis. Cantos retos.
- Localização aproximada, pedida só por toque.
- Sem conta nesta versão.
