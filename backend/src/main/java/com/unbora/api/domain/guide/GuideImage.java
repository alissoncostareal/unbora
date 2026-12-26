package com.unbora.api.domain.guide;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Foto enviada pelo admin para a capa e as categorias. Fica no banco, junto do backup. */
@Entity
@Table(name = "guide_images")
public class GuideImage {

    @Id
    private String id;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    @Column(nullable = false, length = GuideImageService.MAX_BYTES)
    private byte[] data;

    protected GuideImage() {
    }

    public GuideImage(String id, String contentType, byte[] data) {
        this.id = id;
        this.contentType = contentType;
        this.data = data;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }
}
