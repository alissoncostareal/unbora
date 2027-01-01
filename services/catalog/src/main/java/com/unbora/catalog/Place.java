package com.unbora.catalog;

import com.fasterxml.jackson.annotation.JsonIgnore;

/** Um lugar do catalogo. Sem nota nem "aberto agora": a fonte aberta nao traz esses dados. */
public record Place(
        String id,
        String city,
        String name,
        String type,
        String cuisine,
        String address,
        double latitude,
        double longitude,
        String openingHours,
        String website,
        /** Foto do proprio lugar: do site dele ou, com credito, da Wikimedia. Nula enquanto nao houver. */
        String photoUrl,
        /** Autor e licenca da foto da Wikimedia; nulo quando a foto veio do site do lugar. */
        String photoCredit,
        String photoPage,
        /** Pagina do lugar no Instagram ou no Facebook, onde ele publica as proprias fotos. */
        String social,
        /** Item do Wikidata que o mapa aberto liga a este lugar. */
        @JsonIgnore String wikidata
) {}
