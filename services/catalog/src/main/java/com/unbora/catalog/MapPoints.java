package com.unbora.catalog;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tira os pontos, com os dados de cada um, de um quadrado de mapa no formato Mapbox Vector Tile. */
final class MapPoints {

    record Point(double lat, double lng, Map<String, String> tags) {
    }

    private MapPoints() {
    }

    static List<Point> read(byte[] tile, String wanted, int zoom, int x, int y) {
        List<Point> points = new ArrayList<>();
        Bytes in = new Bytes(tile);
        while (in.hasMore()) {
            int tag = (int) in.varint();
            if (tag == (3 << 3 | 2)) layer(in.block(), wanted, zoom, x, y, points);
            else in.skip(tag & 7);
        }
        return points;
    }

    private static void layer(Bytes in, String wanted, int zoom, int x, int y, List<Point> points) {
        String name = "";
        List<Bytes> features = new ArrayList<>();
        List<String> keys = new ArrayList<>();
        List<String> values = new ArrayList<>();
        long extent = 4096;
        while (in.hasMore()) {
            int tag = (int) in.varint();
            switch (tag >> 3) {
                case 1 -> name = in.block().text();
                case 2 -> features.add(in.block());
                case 3 -> keys.add(in.block().text());
                case 4 -> values.add(value(in.block()));
                case 5 -> extent = in.varint();
                default -> in.skip(tag & 7);
            }
        }
        if (!name.equals(wanted)) return;
        for (Bytes feature : features) {
            Map<String, String> tags = new HashMap<>();
            Bytes geometry = null;
            while (feature.hasMore()) {
                int tag = (int) feature.varint();
                if (tag >> 3 == 2) {
                    Bytes pairs = feature.block();
                    while (pairs.hasMore()) tags.put(keys.get((int) pairs.varint()), values.get((int) pairs.varint()));
                } else if (tag >> 3 == 4) geometry = feature.block();
                else feature.skip(tag & 7);
            }
            // 9: um unico "va ate aqui", que e como um ponto e escrito
            if (geometry == null || geometry.varint() != 9) continue;
            double px = x + (double) zigzag(geometry.varint()) / extent;
            double py = y + (double) zigzag(geometry.varint()) / extent;
            double side = 1L << zoom;
            points.add(new Point(Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * py / side)))), px / side * 360 - 180, tags));
        }
    }

    private static String value(Bytes in) {
        String value = "";
        while (in.hasMore()) {
            int tag = (int) in.varint();
            switch (tag >> 3) {
                case 1 -> value = in.block().text();
                case 2 -> value = String.valueOf(in.float32());
                case 3 -> value = String.valueOf(in.float64());
                case 4, 5, 7 -> value = String.valueOf(in.varint());
                case 6 -> value = String.valueOf(zigzag(in.varint()));
                default -> in.skip(tag & 7);
            }
        }
        return value;
    }

    private static long zigzag(long value) {
        return (value >>> 1) ^ -(value & 1);
    }
}
