package com.unbora.catalog;

import java.util.Locale;

/** Um ponto do mundo e a celula de importacao em que ele cai. */
record Region(double lat, double lng) {

    static final double IMPORT_RADIUS_KM = 15;

    Region {
        if (Double.isNaN(lat) || Double.isNaN(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) {
            throw new IllegalArgumentException("coordenada invalida");
        }
    }

    /** Celula de 0,1 grau. Quem pede de bairros vizinhos reaproveita a mesma importacao. */
    String cell() {
        return String.format(Locale.ROOT, "%.1f,%.1f", lat, lng);
    }

    static Region ofCell(String cell) {
        String[] point = cell.split(",");
        return new Region(Double.parseDouble(point[0]), Double.parseDouble(point[1]));
    }

    Region cellCenter() {
        return new Region(Math.round(lat * 10) / 10.0, Math.round(lng * 10) / 10.0);
    }
}
