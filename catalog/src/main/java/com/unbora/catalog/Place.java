package com.unbora.catalog;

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
        /** Foto publicada no site do proprio lugar; nula enquanto nao houver. */
        String photoUrl
) {}
