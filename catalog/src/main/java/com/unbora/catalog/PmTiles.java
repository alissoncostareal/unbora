package com.unbora.catalog;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/** Le pedacos de um mapa PMTiles v3 pela rede: o arquivo tem 20 GB, e cada cidade usa uns 20 MB. */
final class PmTiles {

    private static final int HEADER = 127;
    private static final int MAX_RANGE = 8_000_000;
    private static final int MAX_UNZIPPED = 60_000_000;

    record Entry(long id, long offset, int length, int run) {
    }

    private final HttpClient http;
    private final URI file;
    private final long leaves;
    private final long tiles;
    private final Entry[] root;
    private final Map<Long, Entry[]> leafCache = new ConcurrentHashMap<>();
    final int zoom;

    PmTiles(HttpClient http, URI file) throws IOException, InterruptedException {
        this.http = http;
        this.file = file;
        ByteBuffer header = ByteBuffer.wrap(range(0, HEADER)).order(ByteOrder.LITTLE_ENDIAN);
        if (header.get(0) != 'P' || header.get(1) != 'M' || header.get(7) != 3) throw new IOException("nao e PMTiles v3");
        if (header.get(97) != 2 || header.get(98) != 2) throw new IOException("compressao desconhecida");
        leaves = header.getLong(40);
        tiles = header.getLong(56);
        zoom = header.get(101);
        root = directory(range(header.getLong(8), header.getLong(16)));
    }

    /** Conteudo ja descompactado; null quando nao ha nada ali. */
    byte[] tile(int x, int y) throws IOException, InterruptedException {
        long id = tileId(zoom, x, y);
        Entry[] directory = root;
        for (int depth = 0; depth < 4; depth++) {
            Entry entry = find(directory, id);
            if (entry == null) return null;
            if (entry.run > 0) return id - entry.id < entry.run ? unzip(range(tiles + entry.offset, entry.length)) : null;
            directory = leafCache.get(entry.offset);
            if (directory == null) {
                directory = directory(range(leaves + entry.offset, entry.length));
                leafCache.put(entry.offset, directory);
            }
        }
        throw new IOException("indice fundo demais");
    }

    static Entry find(Entry[] directory, long id) {
        int low = 0;
        int high = directory.length - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            if (directory[middle].id <= id) low = middle + 1;
            else high = middle - 1;
        }
        return high < 0 ? null : directory[high];
    }

    /** Posicao do quadrado na curva de Hilbert, contando todos os niveis anteriores. */
    static long tileId(int zoom, int x, int y) {
        long id = 0;
        for (int level = 0; level < zoom; level++) id += 1L << (2 * level);
        for (int side = 1 << (zoom - 1); side > 0; side >>= 1) {
            int right = (x & side) > 0 ? 1 : 0;
            int down = (y & side) > 0 ? 1 : 0;
            id += (long) side * side * ((3 * right) ^ down);
            if (down == 0) {
                if (right == 1) {
                    x = side - 1 - (x & (side - 1));
                    y = side - 1 - (y & (side - 1));
                }
                int swap = x;
                x = y;
                y = swap;
            }
        }
        return id;
    }

    static Entry[] directory(byte[] zipped) throws IOException {
        Bytes in = new Bytes(unzip(zipped));
        int count = (int) in.varint();
        long[] ids = new long[count];
        int[] runs = new int[count];
        int[] lengths = new int[count];
        long last = 0;
        for (int i = 0; i < count; i++) ids[i] = last += in.varint();
        for (int i = 0; i < count; i++) runs[i] = (int) in.varint();
        for (int i = 0; i < count; i++) lengths[i] = (int) in.varint();
        Entry[] entries = new Entry[count];
        for (int i = 0; i < count; i++) {
            long value = in.varint();
            long offset = value == 0 && i > 0 ? entries[i - 1].offset + entries[i - 1].length : value - 1;
            entries[i] = new Entry(ids[i], offset, lengths[i], runs[i]);
        }
        return entries;
    }

    private byte[] range(long offset, long length) throws IOException, InterruptedException {
        if (length <= 0 || length > MAX_RANGE) throw new IOException("pedaco de " + length + " bytes");
        HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(file).timeout(Duration.ofSeconds(30))
                .header("Range", "bytes=" + offset + "-" + (offset + length - 1)).build(), HttpResponse.BodyHandlers.ofByteArray());
        // 200 seria o arquivo inteiro
        if (response.statusCode() != 206) throw new IOException("HTTP " + response.statusCode());
        return response.body();
    }

    private static byte[] unzip(byte[] bytes) throws IOException {
        try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(bytes))) {
            byte[] out = in.readNBytes(MAX_UNZIPPED + 1);
            if (out.length > MAX_UNZIPPED) throw new IOException("pedaco grande demais");
            return out;
        }
    }
}
