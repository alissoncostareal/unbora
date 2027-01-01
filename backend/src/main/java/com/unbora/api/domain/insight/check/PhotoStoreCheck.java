package com.unbora.api.domain.insight.check;

import com.unbora.api.domain.photo.PhotoStore;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(5)
class PhotoStoreCheck implements SystemCheck {

    private final PhotoStore photos;

    PhotoStoreCheck(PhotoStore photos) {
        this.photos = photos;
    }

    @Override
    public String name() {
        return "Envio de fotos";
    }

    @Override
    public Result check() {
        return photos.isConfigured() ? Result.ok("configurado") : Result.off("sem chave do armazenamento");
    }
}
