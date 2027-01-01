# Catalogo de lugares

Microservice que guarda lugares do mundo todo e responde as buscas, no lugar do Text Search do Google.

Na primeira busca numa regiao (celula de ~11 km), ele importa 15 km em volta, em segundo plano, e responde
`X-Catalog-Coverage: pending`. O backend usa o Google so nesse intervalo. Depois a resposta vem do banco.

Os paises em `CATALOG_PRELOAD_COUNTRIES` (padrao `BR`) entram antes de alguem buscar (`CityPreload`): uma cidade a
cada 3 minutos, da maior para a menor, e so quando ninguem espera por outra. O Brasil inteiro sao cerca de 5.000
regioes, uns 11 dias. Para adiantar outro pais, acrescente o codigo dele (`BR,PT,AR`). O resto do mundo entra na
primeira busca. Para em 4 milhoes de lugares, e ai sobra espaco para o que as pessoas buscam.

Os servidores publicos do Overpass e do Nominatim tem limite de uso: se o volume crescer, hospede os seus
(`OVERPASS_URL`, `GEOCODER_URL`).

Fotos: `GET /places/{id}/photo` devolve a foto do lugar. Nenhuma fonte e paga:

- Site do proprio lugar (`SitePhotos`). Depois da importacao, os sites sao visitados em segundo plano, quatro por vez,
  e na hora quando alguem ve um lugar ainda nao visitado. Logotipos e perfis de rede social sao recusados. So sao
  aceitos enderecos publicos, porque o campo do site pode ser editado por qualquer pessoa.
- Wikimedia Commons (`WikiPhotos`), pelo item do Wikidata que o OpenStreetMap liga ao lugar. Vem com `credit` e
  `page`, que precisam aparecer na tela. Nao vale para bares, cafes, restaurantes e casas noturnas.

A consulta ao mapa tem um limite por grupo (cultura e parques; comida), para uma cidade grande nao vir so com
restaurantes. Quem mudar a consulta sobe `IMPORT_VERSION` em `OsmImporter`: as regioes antigas sao refeitas
sozinhas, uma a cada 2 minutos, sem perder as fotos.

Depois do OpenStreetMap, cada regiao recebe os bares, cafes e restaurantes da Overture Maps (`OvertureImporter`),
uma por vez, em segundo plano. O arquivo mundial fica na nuvem da Overture e so os pedacos da regiao sao baixados
(`PmTiles`). O mesmo lugar nas duas bases vira um so: fica o nosso registro, com o site e a rede social que faltarem.
Nao ha limite de lugares por regiao.

`GET /places/{id}/social` devolve o Instagram ou o Facebook do lugar. E so um link: as fotos de la nao sao copiadas.

Como o banco aguenta cidades grandes:

- Guarda so o endereco das fotos, nunca a imagem.
- A busca escolhe os 200 melhores no proprio banco (`PlaceRepository.best`), em vez de carregar a cidade inteira.
- Refazer uma regiao so regrava o que mudou.
- Cresce ate 5 milhoes de lugares, cerca de 2 GB. Acima disso, saem as regioes usadas ha mais tempo
  (`RegionCleanup`). Regiao parada ha um ano tambem sai. Ela volta sozinha se alguem buscar de novo.

`PlaceRepositoryTest` confere isso num Postgres de verdade. Roda no CI, ou aqui com `CATALOG_TEST_DB_URL` apontando
para um banco vazio: o teste apaga as tabelas do catalogo.

Dados: (c) colaboradores do OpenStreetMap, licenca ODbL, e Overture Maps Foundation. Lista de cidades: GeoNames, CC BY 4.0. O site e o app precisam mostrar
esses creditos.

## Rodar

    CATALOG_DB_URL=jdbc:postgresql://localhost:5432/unbora CATALOG_DB_USER=unbora \
    CATALOG_ADMIN_TOKEN=... mvn spring-boot:run

    curl -X POST -H "X-Admin-Token: ..." "http://localhost:3003/admin/import?city=Fortaleza"
    curl "http://localhost:3003/places/search?city=Fortaleza&q=cafeterias"

No backend, `UNBORA_CATALOG_URL=http://localhost:3003` passa a usar o catalogo e desliga as chamadas de
busca e de foto do Google, menos a busca de regiao ainda nao importada.
