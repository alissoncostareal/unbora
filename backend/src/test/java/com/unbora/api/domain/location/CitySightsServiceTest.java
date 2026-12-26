package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CitySightsServiceTest {

    private static JsonNode json(String text) throws Exception {
        return new ObjectMapper().readTree(text.replace('\'', '"'));
    }

    private static String page(String title, String description, String file, int w, int h) {
        return "{'title':'" + title + "','description':'" + description + "','pageimage':'" + file
                + "','thumbnail':{'width':" + w + ",'height':" + h + "},'coordinates':[{'lat':-3.72,'lon':-38.5}]}";
    }

    @Test
    void ficaSoComPasseioComFotoDeitada() throws Exception {
        JsonNode pages = json("{'1':" + page("Theatro José de Alencar", "teatro em Fortaleza", "Theatro.jpg", 1600, 1200)
                + ",'2':" + page("Instituto Doutor José Frota", "hospital", "Ijf.jpg", 1600, 1200)
                + ",'3':" + page("Praça do Ferreira", "praça", "Mapa.svg", 1600, 1200)
                + ",'4':" + page("Igreja do Rosário", "igreja", "Rosario.jpg", 900, 1400)
                + ",'5':" + page("Ministério da Justiça", "museu antigo", "Min.jpg", 1600, 1000) + "}");
        List<CitySightsService.Candidate> found = CitySightsService.choose(pages, -3.73, -38.52);
        assertEquals(1, found.size());
        assertEquals("Theatro José de Alencar", found.get(0).name());
    }

    @Test
    void creditoSemHtml() throws Exception {
        JsonNode meta = json("{'Artist':{'value':'<a href=x>Ana Lima</a>'},'LicenseShortName':{'value':'CC BY-SA 4.0'}}");
        assertEquals("Ana Lima, CC BY-SA 4.0", CitySightsService.credit(meta));
    }
}
