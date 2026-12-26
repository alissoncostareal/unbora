package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityPhotoServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode json(String text) throws Exception {
        return mapper.readTree(text.replace('\'', '"'));
    }

    @Test
    void ignoraArtigoDeOutraCoisaComOMesmoNome() throws Exception {
        // "Santa Maria" redireciona para a mae de Jesus: sem coordenadas, sem descricao de cidade
        JsonNode pages = json("{'1':{'title':'Maria (mãe de Jesus)','pageimage':'Madonna.jpg','description':'mãe de Jesus'},"
                + "'2':{'title':'Santa Maria (Rio Grande do Sul)','pageimage':'Montagem_SM.jpg',"
                + "'coordinates':[{'lat':-29.68,'lon':-53.80}]}}");
        Optional<String> file = CityPhotoService.chooseImage(pages,
                List.of("Santa Maria (Rio Grande do Sul)", "Santa Maria"), -29.68, -53.81);
        assertEquals(Optional.of("Montagem_SM.jpg"), file);
    }

    @Test
    void recusaArtigoLongeDaCidadeEscolhida() throws Exception {
        JsonNode pages = json("{'1':{'title':'Fortaleza','pageimage':'Forte.jpg','coordinates':[{'lat':38.7,'lon':-9.1}]}}");
        assertTrue(CityPhotoService.chooseImage(pages, List.of("Fortaleza"), -3.73, -38.52).isEmpty());
    }

    @Test
    void recusaMapaEBrasao() throws Exception {
        JsonNode pages = json("{'1':{'title':'Recife','pageimage':'Mapa_Recife.svg','description':'município'}}");
        assertTrue(CityPhotoService.chooseImage(pages, List.of("Recife"), null, null).isEmpty());
    }

    @Test
    void pexelsSoAceitaFotoQueCitaACidade() throws Exception {
        JsonNode body = json("{'photos':[{'alt':'Old fortress walls in Portugal','url':'https://www.pexels.com/photo/fort-1/',"
                + "'width':4000,'height':2600,'photographer':'A','src':{'large2x':'https://images.pexels.com/1.jpg'}},"
                + "{'alt':'Praia de Iracema at sunset, Fortaleza','url':'https://www.pexels.com/photo/praia-2/',"
                + "'width':4000,'height':2600,'photographer':'Bia','src':{'large2x':'https://images.pexels.com/2.jpg'}}]}");
        CityPhotoService.CityPhoto photo = CityPhotoService.choosePexels(body, "Fortaleza").orElseThrow();
        assertEquals("https://images.pexels.com/2.jpg", photo.image());
        assertEquals("Bia, Pexels", photo.credit());
    }

    @Test
    void pexelsIgnoraAcentoENomeDentroDeOutraPalavra() throws Exception {
        JsonNode body = json("{'photos':[{'alt':'Saopaulofilms studio','url':'u','width':4000,'height':2000,'src':{'large2x':'x'}},"
                + "{'alt':'Avenida Paulista, Sao Paulo','url':'v','width':4000,'height':2000,'src':{'large2x':'y'}}]}");
        assertEquals("y", CityPhotoService.choosePexels(body, "São Paulo").orElseThrow().image());
    }

    @Test
    void montaCreditoSemHtml() throws Exception {
        JsonNode pages = json("{'1':{'imageinfo':[{'thumburl':'https://upload.wikimedia.org/x.jpg','width':2000,'height':1200,"
                + "'descriptionurl':'https://commons.wikimedia.org/wiki/File:X.jpg',"
                + "'extmetadata':{'Artist':{'value':'<a href=\\'u\\'>Ana</a>'},'LicenseShortName':{'value':'CC BY 2.0'}}}]}}");
        CityPhotoService.CityPhoto photo = CityPhotoService.photoFrom(pages, "X.jpg").orElseThrow();
        assertEquals("Ana, CC BY 2.0", photo.credit());
        assertEquals("https://upload.wikimedia.org/x.jpg", photo.image());
    }
}
