package com.unbora.api.domain.guide;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/guide")
public class GuideController {

    private final GuideService guideService;

    private final GuideImageService imageService;

    public GuideController(GuideService guideService, GuideImageService imageService) {
        this.guideService = guideService;
        this.imageService = imageService;
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> image(@PathVariable String id) {
        GuideImage image = imageService.find(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("Cross-Origin-Resource-Policy", "cross-origin")
                .body(image.getData());
    }

    @GetMapping
    public Map<String, Object> catalog() {
        return guideService.catalog(false);
    }
}
