package com.unbora.catalog;

import java.util.ArrayList;
import java.util.List;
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

    /**
     * Celulas com o centro a ate 8 km do ponto. O canto de uma celula ja fica a essa distancia do proprio centro,
     * entao qualquer uma delas, importada, cobre o ponto tao bem quanto a dele.
     */
    List<String> coveringCells() {
        List<String> cells = new ArrayList<>(List.of(cell()));
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                double y = (Math.round(lat * 10) + dy) / 10.0;
                double x = (Math.round(lng * 10) + dx) / 10.0;
                if (Math.abs(y) > 90 || Math.abs(x) > 180) continue;
                double km = Math.hypot((y - lat) * 111, (x - lng) * 111 * Math.cos(Math.toRadians(lat)));
                String cell = new Region(y, x).cell();
                if (km <= 8 && !cells.contains(cell)) cells.add(cell);
            }
        }
        return cells;
    }

    Region cellCenter() {
        return new Region(Math.round(lat * 10) / 10.0, Math.round(lng * 10) / 10.0);
    }
}
