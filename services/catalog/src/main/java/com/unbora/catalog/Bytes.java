package com.unbora.catalog;

import java.nio.charset.StandardCharsets;

/** Leitura dos numeros de tamanho variavel usados pelo PMTiles e pelo formato de mapa (protobuf). */
final class Bytes {

    private final byte[] data;
    private final int end;
    private int at;

    Bytes(byte[] data) {
        this(data, 0, data.length);
    }

    private Bytes(byte[] data, int from, int end) {
        this.data = data;
        this.at = from;
        this.end = end;
    }

    boolean hasMore() {
        return at < end;
    }

    long varint() {
        long value = 0;
        for (int shift = 0; shift < 64; shift += 7) {
            byte next = data[at++];
            value |= (long) (next & 0x7f) << shift;
            if (next >= 0) return value;
        }
        throw new IllegalArgumentException("numero invalido");
    }

    /** Um trecho com o tamanho na frente, lido sem copiar. */
    Bytes block() {
        int length = (int) varint();
        if (length < 0 || length > end - at) throw new IllegalArgumentException("trecho invalido");
        Bytes block = new Bytes(data, at, at + length);
        at += length;
        return block;
    }

    String text() {
        return new String(data, at, end - at, StandardCharsets.UTF_8);
    }

    double float64() {
        long bits = 0;
        for (int i = 0; i < 8; i++) bits |= (data[at + i] & 0xffL) << (8 * i);
        at += 8;
        return Double.longBitsToDouble(bits);
    }

    double float32() {
        int bits = 0;
        for (int i = 0; i < 4; i++) bits |= (data[at + i] & 0xff) << (8 * i);
        at += 4;
        return Float.intBitsToFloat(bits);
    }

    void skip(int wire) {
        switch (wire) {
            case 0 -> varint();
            case 1 -> at += 8;
            case 2 -> block();
            case 5 -> at += 4;
            default -> throw new IllegalArgumentException("campo invalido");
        }
    }
}
