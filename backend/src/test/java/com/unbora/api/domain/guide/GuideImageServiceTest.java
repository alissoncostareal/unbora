package com.unbora.api.domain.guide;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class GuideImageServiceTest {

    @Test
    void reconheceFotoPeloConteudo() {
        byte[] jpeg = {(byte) 0xff, (byte) 0xd8, (byte) 0xff, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        assertEquals("image/jpeg", GuideImageService.detect(jpeg));
    }

    @Test
    void recusaSvgEHtml() {
        assertNull(GuideImageService.detect("<svg onload=alert(1)>".getBytes()));
    }
}
