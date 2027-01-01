package com.unbora.api.domain.photo;

import com.unbora.api.ai.GooglePlacesDiscoveryService;
import com.unbora.api.common.exception.ApiException;
import com.unbora.api.domain.user.User;
import com.unbora.api.domain.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PlaceUploadTest {

    private static final String PLACE = "osm-node-1";

    private final PlaceUploadRepository uploads = mock(PlaceUploadRepository.class);
    private final PhotoStore store = mock(PhotoStore.class);
    private final UserRepository users = mock(UserRepository.class);
    private final GooglePlacesDiscoveryService places = mock(GooglePlacesDiscoveryService.class);
    private final PlaceUploadService service = new PlaceUploadService(uploads, store, users, places, "https://api.unbora.test/");

    @BeforeEach
    void open() {
        when(store.isConfigured()).thenReturn(true);
        when(places.usesCatalog()).thenReturn(true);
        when(places.catalogName(PLACE)).thenReturn(Optional.of(new GooglePlacesDiscoveryService.CatalogName("Bar do Ze", "Fortaleza")));
        when(users.findById("u1")).thenReturn(Optional.of(user("Maria da Silva", false)));
        when(users.findById("convidado")).thenReturn(Optional.of(user("Convidado", true)));
    }

    /** Exemplo publicado na documentacao da AWS (GET Object). */
    @Test
    void assinaturaBateComOExemploDaAws() {
        String empty = PhotoStore.sha256(new byte[0]);
        Map<String, String> headers = new TreeMap<>(Map.of("host", "examplebucket.s3.amazonaws.com", "range", "bytes=0-9",
                "x-amz-content-sha256", empty, "x-amz-date", "20130524T000000Z"));
        String signed = PhotoStore.authorization("GET", "/test.txt", headers, empty, "us-east-1",
                "AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY");
        assertTrue(signed.endsWith("Signature=f0e8bdb87c964420e857bd35b5d6ed310bd44f0170aba48dd91039c6036bdb41"), signed);
    }

    @Test
    void fotoNovaFicaEsperandoEComONomeDoCatalogo() throws IOException {
        service.receive(PLACE, "u1", jpeg(800, 600));
        ArgumentCaptor<PlaceUpload> saved = ArgumentCaptor.forClass(PlaceUpload.class);
        verify(uploads).save(saved.capture());
        assertEquals("PENDING", saved.getValue().getStatus());
        assertEquals("Bar do Ze", saved.getValue().getPlaceName());
        assertEquals("Maria", saved.getValue().getAuthor());
        verify(store).put(eq("places/" + saved.getValue().getId() + ".jpg"), any());

        when(uploads.findById(saved.getValue().getId())).thenReturn(Optional.of(saved.getValue()));
        assertThrows(ApiException.class, () -> service.published(saved.getValue().getId()), "sem aprovacao ninguem ve");
    }

    @Test
    void semContaAcimaDoLimiteOuRepetidaNaoEntra() throws IOException {
        byte[] photo = jpeg(800, 600);
        assertThrows(ApiException.class, () -> service.receive(PLACE, "convidado", photo));
        assertThrows(ApiException.class, () -> service.receive(PLACE, "ninguem", photo));
        assertThrows(ApiException.class, () -> service.receive("osm-node-2", "u1", photo), "lugar que nao existe");
        when(uploads.existsByHash(anyString())).thenReturn(true);
        assertThrows(ApiException.class, () -> service.receive(PLACE, "u1", photo));
        when(uploads.existsByHash(anyString())).thenReturn(false);
        when(uploads.countByUserIdAndCreatedAtAfter(eq("u1"), any())).thenReturn(5L);
        assertThrows(ApiException.class, () -> service.receive(PLACE, "u1", photo));
        verify(store, never()).put(any(), any());
    }

    @Test
    void osDadosEscondidosNoArquivoSomem() throws IOException {
        byte[] plain = jpeg(800, 600);
        byte[] secret = "Exif\0\0GPS -3.7319 -38.5267".getBytes(StandardCharsets.ISO_8859_1);
        ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(plain, 0, 2);
        file.write(new byte[]{(byte) 0xff, (byte) 0xe1, 0, (byte) (secret.length + 2)});
        file.write(secret);
        file.write(plain, 2, plain.length - 2);
        file.write("<script>".getBytes(StandardCharsets.US_ASCII));

        String clean = new String(PlaceUploadService.clean(file.toByteArray()), StandardCharsets.ISO_8859_1);
        assertFalse(clean.contains("GPS"));
        assertFalse(clean.contains("<script>"));
    }

    @Test
    void soEntraImagemDeTamanhoRazoavel() throws IOException {
        assertThrows(ApiException.class, () -> PlaceUploadService.clean("<html>nao e foto, mas tem texto</html>".getBytes(StandardCharsets.UTF_8)));
        assertThrows(ApiException.class, () -> PlaceUploadService.clean(new byte[0]));
        byte[] small = jpeg(300, 300);
        byte[] huge = jpeg(2100, 500);
        assertThrows(ApiException.class, () -> PlaceUploadService.clean(small));
        assertThrows(ApiException.class, () -> PlaceUploadService.clean(huge));
    }

    @Test
    void tresContasDiferentesTiramAFotoDoAr() {
        PlaceUpload upload = new PlaceUpload("f1", PLACE, "Bar do Ze", "Fortaleza", "u9", "Ana", "h");
        upload.approve();
        for (int i = 0; i < 5; i++) upload.report("u1");
        assertEquals(1, upload.getReports());
        upload.report("u2");
        assertTrue(upload.isApproved());
        upload.report("u3");
        assertFalse(upload.isApproved());
        upload.approve();
        assertEquals(0, upload.getReports());
    }

    @Test
    void creditoMostraSoOPrimeiroNome() {
        assertEquals("Maria", PlaceUploadService.firstName("  Maria da Silva "));
        assertEquals("Unbora", PlaceUploadService.firstName("maria@exemplo.com"));
        assertEquals("Unbora", PlaceUploadService.firstName(null));
    }

    private static User user(String name, boolean guest) {
        User user = new User();
        user.setName(name);
        user.setGuest(guest);
        return user;
    }

    private static byte[] jpeg(int width, int height) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "jpeg", out);
        return out.toByteArray();
    }
}
