# Onde continuar: app Android do Unbora

Atualizado em 01/01/2027. Leia antes `AGENTS.md` (raiz) e `docs/superpowers/specs/2026-12-30-android-app-design.md`, que tem o desenho aprovado. Não é preciso aprovar de novo.

## Estado
- O app React Native saiu. O código antigo está no git, no commit `ce3ac88`, em `mobile/`.
- `core/` tem horários, fuso, baralho, indicação, busca de cidade, junção do catálogo e cliente da API, com testes.
- `app/` tem todas as telas e compila em debug e release. Verificado no emulador (Android 16) com a versão de release: fluxo completo, sem rede, cidade nova, fonte em 200% e tela deitada.

## Problemas abertos
1. **Rede que perde consultas de DNS.** Aconteceu no Mac e no Windows. No app, `PatientDns` repete a consulta e a busca de cidade mostra na hora as de `KnownCities`. No Gradle, se aparecer "Plugin was not found" ou "Failed to install SDK", basta repetir. As fotos tentam de novo sozinhas (`SteadyImage`). Para testar imagens no emulador em rede ruim, abrir com `-dns-server 1.1.1.1,8.8.8.8`.
2. **Pouca memória no Mac (8 GB).** Não compilar com o emulador aberto.
3. **`POST /api/recommendations` não serve para o "Pedir".** Levou 23,7 s, sem motivo nem horário. A escolha é feita no aparelho por `Advisor`.
4. **Cidade nova começa vazia.** Resolvido no app: `CatalogLoader` avisa que está preparando e tenta de novo a cada 15 s, por cerca de 5 minutos.
5. **`/locations/places` devolve no máximo 50 lugares por busca.** Resolvido no app: `CatalogLoader` junta 11 buscas.
6. **Não há eventos reais.** A API tinha só exemplos de outubro; agora ela esconde evento que já passou. Fica fora do app até existir agenda de verdade.
7. **iPhone sem app** até a próxima etapa.
8. **Foto só de parte dos lugares.** O catálogo procura a foto sozinho, sem serviço pago: no site do próprio lugar e, para museus, parques, teatros e pontos conhecidos, na Wikimedia, com autor e licença. Em São Paulo, só 639 de 8.000 lugares têm site, e cerca de um em cada quatro sites rende foto. Alguns sites usam cartaz de promoção no lugar da foto. Os outros lugares usam um cartaz na cor do tipo; a página do lugar tem um mapa do quarteirão, desenhado pelo app com dados abertos (OpenFreeMap).
9. **Falta testar** com leitor de tela e em aparelho real (vibração, botão de localização).
10. **Cobrança do lojista.** PIX pelo Mercado Pago, no servidor, desde 01/01/2027. O app não tem pagamento: trocar de provedor não exige versão nova. Falta confirmar com uma fatura real.
11. **Traduções sem revisão de nativo.** Escritas por IA em 31/12/2026. Revisar antes de publicar, principalmente japonês, coreano, chinês e árabe. A troca de idioma em Android 12 ou mais antigo usa outro caminho (`Languages.wrap`) e ainda não foi testada em aparelho.

## Fotos e lugares em qualquer cidade (01/01/2027)
Objetivo do dono: o app funcionar em qualquer cidade do mundo com o mínimo de custo.

**Como funciona:** a primeira busca numa cidade nova importa os lugares do OpenStreetMap, em segundos ou poucos minutos. Depois o catálogo procura as fotos sozinho, nos sites dos lugares e na Wikimedia. Nenhuma fonte é paga.

**Feito:**
- Cada grupo da consulta tem o seu limite, então cidade grande vem com parques e museus. Paris foi de 1 para 1.808 parques. As regiões antigas são refeitas sozinhas.
- Oito cidades nunca buscadas, em cinco continentes, foram importadas pela API pública.
- Nome de cidade em outra escrita aparece em inglês para quem digita em letras latinas.
- A fila de sites de 01/01 foi visitada pelo computador do dono, com as mesmas regras do catálogo. Cerca de um site em cada três rende foto. As falhas são quase todas definitivas: site fora do ar, certificado inválido ou bloqueio a robôs.
- Foto de banco de imagem é recusada pelo endereço do arquivo.
- O banco guarda só o endereço da foto. A busca escolhe os melhores lugares no próprio banco, e refazer uma região só regrava o que mudou. O teto é de 5 milhões de lugares, cerca de 2 GB; acima disso saem as regiões usadas há mais tempo (`RegionCleanup`).
- O catálogo caiu duas vezes por memória em 01/01. O limite passou de 640 Mi para 1 Gi.
- Bares, cafés e restaurantes também vêm da Overture Maps, com o link do Instagram ou do Facebook do lugar ("Fotos no Instagram"). Medido em 01/01/2027: Mossoró foi de 183 para 613 lugares e Punta del Este, de 267 para 520. Traz muitos lugares e links, mas poucas fotos.

**Falta:**
1. **Conferir o crédito das fotos** na tela do app e do site. No app, só aparece com uma versão nova.
2. **Nomes de cidade em inglês, não em português.** O Photon só oferece inglês, francês e alemão.
3. **Servidores públicos têm limite de uso** (Overpass, Photon). Oito cidades pedidas de uma vez já causaram um HTTP 429; o catálogo tentou outro servidor e importou. Se o volume crescer, hospedar os próprios.
4. **Rede de lojas** usa a mesma foto do site da marca em todas as unidades.

**Já verificado, não repetir:**
- Foto de capa do Facebook exige aprovação da Meta e quase sempre é logotipo. Fotos de rua abertas (Panoramax, KartaView) mostram a pista, não o lugar. O Mapillary exige chave e tem termos comerciais restritivos.
- As fotos da época do Google estão no banco (`place_photo_cache`, 1.984 links de 620 lugares), mas não resolvem: os links vencem, quase todas as pesquisas são de Fortaleza, renovar é pago e os termos do Google não permitem guardar cópia.
- O check `Workers Builds: unbora`, do Cloudflare, falha desde antes do PR #8. Causa não investigada.
- Dois merges seguidos na `main` cancelam o deploy anterior no meio. Esperar o primeiro terminar.

## Tarefas fora do app
1. **Imagens de `/events` pelo proxy da API.** Publicado. `EventsService.toRecord` troca a URL na saída, o que cobre também os eventos já salvos.
2. **Credencial do Google Places, feito pelo dono no Google Cloud.** Trocar a chave, restringir a nova ao IP da VPS e à Places API, e definir limite diário. Atualizar o secret `GOOGLE_PLACES_API_KEY` do environment `production`. As URLs salvas passam a usar a chave nova sozinhas.
3. **Assinatura para a Play Store.** A versão 2.0.0 está na loja desde 31/12/2026. A chave de envio original foi encontrada no Mac do dono em 02/01/2027 e continua valendo, por decisão dele. **Não pedir a troca da chave no Play Console e não criar outra.** O SHA-1 do certificado de envio é `D5:B4:91:4B:17:09:0E:D9:85:0D:35:38:50:DF:E4:CA:46:0F:11:CE`; conferir com o que aparece no Play Console antes de enviar. A chave criada no Windows em 01/01/2027 não deve assinar versões. Em computador novo, o dono leva o `.jks` e a senha por caminhos separados; os dois ficam em `mobile/` (`unbora-upload.jks` e `keystore.properties`), fora do git. Cada envio precisa de um `versionCode` maior.

## Conta, passos e gosto (versão 2.1.0)
- Os passos (abrir lugar, salvar, rota etc.) vão em lotes para `/api/insights/usage`. A API devolve o gosto por tipo, e o Início sobe os tipos preferidos sem esconder os outros. A ordem nova só entra na próxima montagem da lista.
- Em Configurações a pessoa sai, apaga o histórico ou exclui a conta.
- Anúncio aparece no Início com a palavra "Patrocinado", depois do segundo lugar.
- Teste contra a API local: `./gradlew :app:assembleDebug -Punbora.apiUrl=http://10.0.2.2:3001/`.

**Falta:**
1. **Entrar com o Google.** O botão aparece desde a 2.1.1, com o mesmo cliente web do site. O login só funciona se o mesmo projeto do Google Cloud tiver um cliente Android com o pacote `com.unbora.app` e o SHA-1 da chave de assinatura do Play. Falta conferir isso e testar em aparelho real.
2. **Trocar a senha por e-mail.** O envio (Resend) está configurado em produção. Falta testar com um e-mail de verdade.
3. **Play Console:** declarar e-mail, nome, uso do app e travamentos em Segurança dos dados, e dar uma conta de teste à revisão do Google.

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
- A primeira tela é cadastro ou entrada, pedido do dono em 01/01/2027. Sem conta não se usa o app.
