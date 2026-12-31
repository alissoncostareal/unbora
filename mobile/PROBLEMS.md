# Onde continuar: app Android do Unbora

Atualizado em 31/12/2026. Leia antes `AGENTS.md` (raiz) e `docs/superpowers/specs/2026-12-30-android-app-design.md`, que tem o desenho aprovado. Não é preciso aprovar de novo.

## Estado
- O app React Native saiu. O código antigo está no git, no commit `ce3ac88`, em `mobile/`.
- `core/` tem horários, fuso, baralho, indicação, busca de cidade, junção do catálogo e cliente da API, com testes.
- `app/` tem todas as telas e compila em debug e release. Verificado no emulador (Android 16) com a versão de release: fluxo completo, sem rede, cidade nova, fonte em 200% e tela deitada.

## Próximo passo: testar a versão de loja (em outro computador)
O `.aab` assinado 2.0.0 (código 100) foi gerado do commit `79fdc8d`. **Ele ainda não foi aberto em nenhum aparelho.** Só a versão de teste (debug) desse código rodou no emulador. No Mac o disco encheu durante a tentativa. Não enviar para aprovação antes deste teste.

**Preparar**
1. Ter uns 5 GB livres. Não compilar com o emulador aberto se a memória for de 8 GB.
2. Pegar com o dono o arquivo `unbora-2.0.0-100.aab`. SHA-256: `a06a3f0f59dec0c38c3fda0e667411c539a300218fe783e8d49b388767ce0c0d`. Sem o arquivo, gerar um equivalente, sem assinatura: `git checkout 79fdc8d`, entrar em `mobile/` e rodar `./gradlew :app:bundleRelease`.
3. A chave de assinatura não é necessária aqui: sem ela, o `bundletool` assina com a chave de debug do computador.

**Instalar** (`bundletool`: github.com/google/bundletool)
```
bundletool build-apks --mode=universal --bundle=unbora-2.0.0-100.aab --output=unbora.apks
unzip unbora.apks universal.apk
adb uninstall com.unbora.app
adb install universal.apk
```
O `uninstall` apaga os dados do app no aparelho de teste. No emulador, ele falha se o app não estiver instalado; pode seguir.

**Conferir**
- [ ] Abre do zero, com o ícone "u.", e deixa escolher a cidade.
- [ ] Início, Explorar, Pedir e Você carregam, com fotos e paginação.
- [ ] A página do lugar abre, com foto, mapa e rota.
- [ ] "Já fui" oferece "Postar no story", e a figurinha "Estive aqui" chega ao compartilhamento.
- [ ] Trocar o idioma funciona, incluindo árabe (tela da direita para a esquerda).
- [ ] Fechar e abrir sem internet mostra os lugares guardados.
- [ ] `adb logcat -d -b crash` não mostra erro do app.

O risco próprio desta versão é o código reduzido (`isMinifyEnabled`), que pode quebrar algo que funciona no debug. Se tudo passar, avisar o dono para enviar para aprovação. Se falhar, corrigir e gerar outro pacote com `versionCode` maior.

## Problemas abertos
1. **Rede que perde consultas de DNS.** Aconteceu no Mac e no Windows. No app, `PatientDns` repete a consulta e a busca de cidade mostra na hora as de `KnownCities`. No Gradle, se aparecer "Plugin was not found" ou "Failed to install SDK", basta repetir. As fotos tentam de novo sozinhas (`SteadyImage`). Para testar imagens no emulador em rede ruim, abrir com `-dns-server 1.1.1.1,8.8.8.8`.
2. **Pouca memória no Mac (8 GB).** Não compilar com o emulador aberto.
3. **`POST /api/recommendations` não serve para o "Pedir".** Levou 23,7 s, sem motivo nem horário. A escolha é feita no aparelho por `Advisor`.
4. **Cidade nova começa vazia.** Resolvido no app: `CatalogLoader` avisa que está preparando e tenta de novo a cada 15 s, por cerca de 5 minutos.
5. **`/locations/places` devolve no máximo 50 lugares por busca.** Resolvido no app: `CatalogLoader` junta 11 buscas.
6. **Não há eventos reais.** A API tinha só exemplos de outubro; agora ela esconde evento que já passou. Fica fora do app até existir agenda de verdade.
7. **iPhone sem app** até a próxima etapa.
8. **Foto só de parte dos lugares.** A API procura a foto no site do próprio lugar quando alguém o vê, sem serviço pago. Em Fortaleza, isso cobre 40 dos 550 lugares com horário. Alguns sites usam cartaz de promoção no lugar da foto. Os outros usam um cartaz na cor do tipo; a página do lugar tem um mapa do quarteirão, desenhado pelo app com dados abertos (OpenFreeMap).
9. **Falta testar** com leitor de tela e em aparelho real (vibração, botão de localização).
10. **Cobrança do lojista é manual.** O código PIX gerado em `SponsoredPlaceService` é de demonstração: nenhum banco o aceita. O saldo só entra quando o administrador confirma a fatura. Antes de vender anúncio, integrar um provedor de pagamento.
11. **Traduções sem revisão de nativo.** Escritas por IA em 31/12/2026. Revisar antes de publicar, principalmente japonês, coreano, chinês e árabe. A troca de idioma em Android 12 ou mais antigo usa outro caminho (`Languages.wrap`) e ainda não foi testada em aparelho.

## Tarefas fora do app
1. **Imagens de `/events` pelo proxy da API.** Publicado. `EventsService.toRecord` troca a URL na saída, o que cobre também os eventos já salvos.
2. **Credencial do Google Places, feito pelo dono no Google Cloud.** Trocar a chave, restringir a nova ao IP da VPS e à Places API, e definir limite diário. Atualizar o secret `GOOGLE_PLACES_API_KEY` do environment `production`. As URLs salvas passam a usar a chave nova sozinhas.
3. **Assinatura para a Play Store.** A chave foi criada em 31/12/2026 e fica só com o dono, fora do git. Não criar outra: as atualizações do app dependem dela. Para gerar um pacote assinado, criar `keystore.properties` em `mobile/` (fora do git) com `storeFile`, `storePassword`, `keyAlias` e `keyPassword`. Sem ele a release sai sem assinatura.

## Skills usadas no design
- `impeccable`: redesenho das telas, a partir da tela de cidade.
- `emil-design-eng`: revisão e polimento de cartões, listas, régua da hora, navegação e estados de toque.

## Git
- Push em `main` publica em produção. Não enviar direto para lá.
- O repositório é público: nunca escrever chave, senha ou token em arquivo, commit ou PR.

## Idiomas
- Dez: português, inglês, espanhol, francês, alemão, italiano, japonês, coreano, chinês simplificado e árabe. Idioma sem tradução cai no inglês (`res/values`).
- O `:core` não tem texto de tela. Tudo passa por `Words`, que lê os recursos e formata hora, distância e plural.
- Para incluir um idioma: `res/values-xx/strings.xml` com todas as chaves, `Languages.ALL`, `res/xml/locales.xml` e `localeFilters` no `app/build.gradle.kts`.
- Humor e companhia: em português vale o texto do admin; nos outros idiomas, a tradução do app. Opção nova criada no admin aparece em português até ser traduzida.

## Postar no story
- Botão na página do lugar (`ui/Story.kt`). Desenha a figurinha (tipo, nome, bairro, cidade, marca) e o fundo: a foto do lugar com o crédito escrito nela, ou a cor do tipo.
- **Falta o ID do app na Meta**, em `unbora.metaAppId` no `gradle.properties` (criar em developers.facebook.com; é público). Com ele e o Instagram instalado, a figurinha chega solta no editor do story.
- Sem o ID ou sem o Instagram, vai uma imagem única pelo compartilhamento do celular.
- Testado com um app receptor de mentira, que leu as duas imagens. Falta testar no Instagram de verdade, com o ID real.
- A figurinha é só imagem: não abre link nem preenche a localização do Instagram.
- Marcar "Já fui" oferece o story com a figurinha "Estive aqui". O endereço unbora.com.br vai escrito nela.
- O nome do app clicável no topo do story, como o do Spotify, não está na documentação aberta da Meta: depende de parceria.
- Ícone: o "u." da marca escrita, sobre `@color/icon`.

## Decisões que não mudam
- Só dizer "aberto" com horário legível, no fuso da cidade. Lugar sem horário aparece à parte, dizendo isso.
- Nunca usar foto que não seja do próprio lugar. Fotos reais da cidade e de pontos conhecidos, sempre com crédito. Crédito também ao OpenStreetMap.
- Todas as telas são escuras, como a escolha da cidade. Trocado em 31/12/2026 a pedido do dono: as telas claras e cinza pareciam vazias.
- A cor diz o tipo de programa (`Kind.tone`): comer, beber, cultura e ar livre. Lugar sem foto vira um cartaz nessa cor, nunca um espaço cinza.
- O Início abre com a foto da cidade. Listas vêm em páginas: 15 no Início, 20 em Explorar e na busca, 3 em Pedir.
- Verde só para "aberto". Sem emojis. Cantos retos.
- Localização aproximada, pedida só por toque.
- Sem conta nesta versão.
