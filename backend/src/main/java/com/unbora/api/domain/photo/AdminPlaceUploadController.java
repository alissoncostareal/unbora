package com.unbora.api.domain.photo;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/admin/photos")
@PreAuthorize("hasAnyRole('SUPERADMIN', 'ADMIN')")
@SecurityRequirement(name = "bearerAuth")
public class AdminPlaceUploadController {

    private final PlaceUploadService uploads;

    public AdminPlaceUploadController(PlaceUploadService uploads) {
        this.uploads = uploads;
    }

    @GetMapping
    public List<PlaceUpload> waiting() {
        return uploads.waiting();
    }

    @GetMapping("/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(CacheControl.noStore()).body(uploads.image(id));
    }

    @PostMapping("/{id}/approve")
    public Map<String, String> approve(@PathVariable String id) {
        uploads.approve(id);
        return Map.of("id", id);
    }

    @PostMapping("/{id}/reject")
    public Map<String, String> reject(@PathVariable String id) {
        uploads.reject(id);
        return Map.of("id", id);
    }
}
