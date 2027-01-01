package com.unbora.catalog;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Separa foto de logotipo. Logo e arte de divulgacao tem poucas cores e muita area chapada; foto, o contrario.
 * Os limites vieram das imagens de capa de 55 sites de Fortaleza. Na duvida, recusa: sem foto e melhor que foto errada.
 */
final class PhotoCheck {

    private static final int MIN_WIDTH = 480;
    private static final int MIN_HEIGHT = 320;
    private static final long MAX_PIXELS = 24_000_000;
    private static final int GRID = 64;
    private static final int MIN_COLORS = 170;
    private static final double MAX_FLAT = 0.22;

    private PhotoCheck() {}

    static boolean isPhoto(byte[] bytes) throws IOException {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return false;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                // o tamanho sai do cabecalho, antes de gastar memoria com a imagem
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                double shape = (double) width / height;
                if (width < MIN_WIDTH || height < MIN_HEIGHT || (long) width * height > MAX_PIXELS || shape < 0.6 || shape > 2.6) {
                    return false;
                }
                ImageReadParam param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.min(width, height) / (GRID * 2));
                param.setSourceSubsampling(step, step, 0, 0);
                return looksLikePhoto(reader.read(0, param));
            } finally {
                reader.dispose();
            }
        } catch (RuntimeException e) {
            // leitores de imagem lancam de tudo com arquivo quebrado
            throw new IOException("imagem ilegivel", e);
        }
    }

    static boolean looksLikePhoto(BufferedImage image) {
        int[] counts = new int[4096];
        for (int y = 0; y < GRID; y++) {
            for (int x = 0; x < GRID; x++) {
                int argb = image.getRGB(x * image.getWidth() / GRID, y * image.getHeight() / GRID);
                if ((argb >>> 24) < 250) return false;
                counts[(argb >> 12 & 0xf00) | (argb >> 8 & 0xf0) | (argb >> 4 & 0xf)]++;
            }
        }
        int colors = 0;
        int largest = 0;
        for (int count : counts) {
            if (count > 0) colors++;
            largest = Math.max(largest, count);
        }
        return colors >= MIN_COLORS && largest <= MAX_FLAT * GRID * GRID;
    }
}
