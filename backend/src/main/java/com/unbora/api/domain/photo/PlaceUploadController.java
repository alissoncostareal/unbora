package com.unbora.api.domain.photo;

import com.unbora.api.common.exception.ApiException;
import com.unbora.api.security.AdminPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/locations")
@Tag(name = "Place photos", description = "Fotos de lugares enviadas por quem tem conta")
public class PlaceUploadController {

    private final PlaceUploadService uploads;

    public PlaceUploadController(PlaceUploadService uploads) {
        this.uploads = uploads;
    }

    @GetMapping("/photos")
    @Operation(summary = "Diz se o envio de fotos esta ligado")
    public Map<String, Boolean> open() {
        return Map.of("open", uploads.isOpen());
    }

    @PostMapping(value = "/places/{placeId}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Enviar uma foto do lugar; ela so aparece depois de aprovada")
    public Map<String, String> send(@PathVariable String placeId, @RequestPart("file") MultipartFile file,
                                    @AuthenticationPrincipal Object principal) throws IOException {
        uploads.receive(placeId, accountId(principal), file.getBytes());
        return Map.of("status", "pending");
    }

    @GetMapping("/photos/{id}.jpg")
    @Operation(summary = "Foto publicada")
    public ResponseEntity<byte[]> photo(@PathVariable String id) {
        // uma hora: foto denunciada ou apagada nao pode ficar guardada por muito tempo
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic())
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(uploads.published(id));
    }

    @PostMapping("/photos/{id}/report")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Denunciar uma foto publicada")
    public Map<String, String> report(@PathVariable String id, @AuthenticationPrincipal Object principal) {
        uploads.report(id, accountId(principal));
        return Map.of("status", "reported");
    }

    /** Sem login, o principal e o texto "anonymousUser". */
    private static String accountId(Object principal) {
        if (principal instanceof AdminPrincipal account) return account.id();
        throw ApiException.unauthorized("Entre na sua conta para continuar.");
    }
}
