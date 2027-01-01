# Catalogo de lugares

Microservice que guarda lugares do mundo todo e responde as buscas, no lugar do Text Search do Google.

Na primeira busca numa regiao (celula de ~11 km), ele importa 15 km em volta, em segundo plano, e responde
`X-Catalog-Coverage: pending`. O backend usa o Google so nesse intervalo. Depois a resposta vem do banco.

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

O banco guarda so o endereco das fotos, nunca a imagem. Regiao sem busca ha 90 dias e apagada, e o teto e de
1.000 regioes, cerca de 1,5 GB (`RegionCleanup`). Ela volta sozinha se alguem buscar de novo.

Dados: (c) colaboradores do OpenStreetMap, licenca ODbL. O site precisa mostrar esse credito.

## Rodar

    CATALOG_DB_URL=jdbc:postgresql://localhost:5432/unbora CATALOG_DB_USER=unbora \
    CATALOG_ADMIN_TOKEN=... mvn spring-boot:run

    curl -X POST -H "X-Admin-Token: ..." "http://localhost:3003/admin/import?city=Fortaleza"
    curl "http://localhost:3003/places/search?city=Fortaleza&q=cafeterias"

No backend, `UNBORA_CATALOG_URL=http://localhost:3003` passa a usar o catalogo e desliga as chamadas de
busca e de foto do Google, menos a busca de regiao ainda nao importada.
