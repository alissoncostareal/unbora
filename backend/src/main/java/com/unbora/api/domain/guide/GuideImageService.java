package com.unbora.api.domain.guide;

import com.unbora.api.common.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class GuideImageService {

    static final int MAX_BYTES = 900_000;

    private final GuideImageRepository images;

    public GuideImageService(GuideImageRepository images) {
        this.images = images;
    }

    /** Devolve o caminho publico da foto. */
    public String store(byte[] data) {
        if (data == null || data.length == 0 || data.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A foto precisa ter até 900 KB.");
        }
        String type = detect(data);
        if (type == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Envie uma foto JPG, PNG ou WebP.");
        }
        String id = UUID.randomUUID().toString();
        images.save(new GuideImage(id, type, data));
        return "/guide/images/" + id;
    }

    public GuideImage find(String id) {
        return images.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Foto não encontrada."));
    }

    /** O tipo vem do conteudo, nunca do nome ou do cabecalho enviado. */
    static String detect(byte[] d) {
        if (d.length < 12) return null;
        if ((d[0] & 0xff) == 0xff && (d[1] & 0xff) == 0xd8 && (d[2] & 0xff) == 0xff) return "image/jpeg";
        if ((d[0] & 0xff) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return null;
    }
}
