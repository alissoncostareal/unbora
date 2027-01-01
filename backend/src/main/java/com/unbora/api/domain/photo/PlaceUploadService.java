package com.unbora.api.domain.photo;

import com.unbora.api.ai.GooglePlacesDiscoveryService;
import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.user.User;
import com.unbora.api.domain.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Recebe fotos de quem tem conta. Nenhuma aparece antes de alguem da equipe aprovar. */
@Service
public class PlaceUploadService {

    static final int MAX_PER_DAY = 5;
    static final int MAX_BYTES = 900_000;
    static final int MIN_SIDE = 400;
    /** O site ja manda com 1600; o teto segura a memoria gasta para abrir a imagem. */
    static final int MAX_SIDE = 2048;

    private final PlaceUploadRepository uploads;
    private final PhotoStore store;
    private final UserRepository users;
    private final GooglePlacesDiscoveryService places;
    private final String publicBaseUrl;

    public PlaceUploadService(PlaceUploadRepository uploads, PhotoStore store, UserRepository users, GooglePlacesDiscoveryService places,
                              @Value("${unbora.public-base-url:}") String publicBaseUrl) {
        this.uploads = uploads;
        this.store = store;
        this.users = users;
        this.places = places;
        this.publicBaseUrl = publicBaseUrl.replaceAll("/+$", "");
    }

    public boolean isOpen() {
        return store.isConfigured() && places.usesCatalog();
    }

    public void receive(String placeId, String userId, byte[] file) {
        if (!isOpen()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "O envio de fotos está indisponível agora. Tente mais tarde.");
        User user = account(userId);
        if (uploads.countByUserIdAndCreatedAtAfter(userId, Instant.now().minus(Duration.ofDays(1))) >= MAX_PER_DAY) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Você já enviou 5 fotos hoje. Volte amanhã.");
        }
        byte[] jpeg = clean(file);
        String hash = PhotoStore.sha256(jpeg);
        if (uploads.existsByHash(hash)) throw ApiException.conflict("Esta foto já foi enviada.");
        // o nome vem do catalogo, e nao de quem envia: e por ele que a equipe confere a foto
        GooglePlacesDiscoveryService.CatalogName place = places.catalogName(placeId)
                .orElseThrow(() -> ApiException.notFound("Lugar não encontrado."));
        String id = UUID.randomUUID().toString();
        store.put(key(id), jpeg);
        try {
            uploads.save(new PlaceUpload(id, placeId, place.name(), place.city(), userId, firstName(user.getName()), hash));
        } catch (RuntimeException e) {
            store.delete(key(id));
            throw e;
        }
    }

    /** A foto publicada mais nova do lugar, com o nome de quem enviou. */
    public Optional<GooglePlacesDiscoveryService.PlacePhoto> photoOf(String placeId) {
        if (!isOpen()) return Optional.empty();
        return uploads.findFirstByPlaceIdAndStatusOrderByCreatedAtDesc(placeId, PlaceUpload.Status.APPROVED.name())
                .map(upload -> new GooglePlacesDiscoveryService.PlacePhoto(
                        publicBaseUrl + "/locations/photos/" + upload.getId() + ".jpg", upload.getAuthor(), null));
    }

    public byte[] published(String id) {
        if (!find(id).isApproved()) throw ApiException.notFound("Foto não encontrada.");
        return store.get(key(id));
    }

    public void report(String id, String userId) {
        account(userId);
        PlaceUpload upload = find(id);
        if (!upload.isApproved()) throw ApiException.notFound("Foto não encontrada.");
        upload.report(userId);
        uploads.save(upload);
    }

    public List<PlaceUpload> waiting() {
        return uploads.waiting(Limit.of(60));
    }

    public byte[] image(String id) {
        return store.get(key(find(id).getId()));
    }

    public void approve(String id) {
        PlaceUpload upload = find(id);
        // a imagem recusada ja foi apagada
        if (PlaceUpload.Status.REJECTED.name().equals(upload.getStatus())) throw ApiException.conflict("Esta foto já foi recusada.");
        upload.approve();
        uploads.save(upload);
    }

    /** A imagem e apagada; o registro fica, para a mesma foto nao voltar. */
    public void reject(String id) {
        PlaceUpload upload = find(id);
        upload.reject();
        uploads.save(upload);
        store.delete(key(id));
    }

    public void deleteOf(String userId) {
        for (PlaceUpload upload : uploads.findByUserId(userId)) {
            if (!PlaceUpload.Status.REJECTED.name().equals(upload.getStatus())) store.delete(key(upload.getId()));
            uploads.delete(upload);
        }
    }

    private PlaceUpload find(String id) {
        return uploads.findById(id).orElseThrow(() -> ApiException.notFound("Foto não encontrada."));
    }

    private User account(String userId) {
        return users.findById(userId == null ? "" : userId).filter(user -> !Boolean.TRUE.equals(user.getGuest()))
                .orElseThrow(() -> ApiException.unauthorized("Entre na sua conta para continuar."));
    }

    private static String key(String id) {
        return "places/" + id + ".jpg";
    }

    static String firstName(String name) {
        String first = name == null ? "" : name.strip().split("\\s+")[0];
        // quem se cadastra com o e-mail no lugar do nome nao o ve publicado
        return first.isEmpty() || first.contains("@") ? "Unbora" : first.substring(0, Math.min(30, first.length()));
    }

    /**
     * Abre a imagem e grava outra do zero. Assim somem a localizacao e os dados do aparelho que a camera guarda no arquivo,
     * e nada que nao seja imagem passa.
     */
    static byte[] clean(byte[] file) {
        if (file.length == 0 || file.length > MAX_BYTES) throw ApiException.badRequest("A foto precisa ter até 900 KB.");
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("jpeg");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (Math.min(width, height) < MIN_SIDE) throw ApiException.badRequest("A foto é pequena demais.");
                if (Math.max(width, height) > MAX_SIDE) throw ApiException.badRequest("A foto é grande demais.");
                BufferedImage plain = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
                Graphics2D canvas = plain.createGraphics();
                canvas.drawImage(reader.read(0), 0, 0, Color.WHITE, null);
                canvas.dispose();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(plain, "jpeg", out);
                return out.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException e) {
            throw ApiException.badRequest("Envie uma foto JPG.");
        }
    }
}
