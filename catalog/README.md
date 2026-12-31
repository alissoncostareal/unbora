# Catalogo de lugares

Microservice que guarda lugares do mundo todo e responde as buscas, no lugar do Text Search do Google.

Na primeira busca numa regiao (celula de ~11 km), ele importa 15 km em volta, em segundo plano, e responde
`X-Catalog-Coverage: pending`. O backend usa o Google so nesse intervalo. Depois a resposta vem do banco.

Os servidores publicos do Overpass e do Nominatim tem limite de uso: se o volume crescer, hospede os seus
(`OVERPASS_URL`, `GEOCODER_URL`).

Fotos: `GET /places/{id}/photo` devolve uma foto do site do proprio lugar. A busca acontece quando alguem ve o
lugar pela primeira vez; a resposta fica no banco por 30 dias. Logotipos e perfis de rede social sao recusados.
So sao aceitos enderecos publicos, porque o campo do site pode ser editado por qualquer pessoa.

Dados: (c) colaboradores do OpenStreetMap, licenca ODbL. O site precisa mostrar esse credito.

## Rodar

    CATALOG_DB_URL=jdbc:postgresql://localhost:5432/unbora CATALOG_DB_USER=unbora \
    CATALOG_ADMIN_TOKEN=... mvn spring-boot:run

    curl -X POST -H "X-Admin-Token: ..." "http://localhost:3003/admin/import?city=Fortaleza"
    curl "http://localhost:3003/places/search?city=Fortaleza&q=cafeterias"

No backend, `UNBORA_CATALOG_URL=http://localhost:3003` passa a usar o catalogo e desliga as chamadas de
busca e de foto do Google, menos a busca de regiao ainda nao importada.
