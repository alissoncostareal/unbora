package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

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

    private static final String BUSY = "{'error':{'code':'cirrussearch-too-busy-error'}}";

    /** Responde "ocupado" no idioma pedido as primeiras vezes; depois entrega um ponto. */
    private static CitySightsService wiki(String busyLang, int busyTimes, AtomicInteger calls) {
        return new CitySightsService() {
            @Override
            JsonNode request(String site, Map<String, String> params) throws Exception {
                if (site.equals("commons")) {
                    return json("{'query':{'pages':{'1':{'title':'File:Theatro.jpg','imageinfo':[{'thumburl':'https://x/t.jpg'}]}}}}");
                }
                if (site.equals(busyLang) && calls.incrementAndGet() <= busyTimes) return json(BUSY);
                return json("{'query':{'pages':{'1':" + page("Theatro", "teatro", "Theatro.jpg", 1600, 1200) + "}}}");
            }
        };
    }

    @Test
    void tentaDeNovoQuandoAWikipediaEstaOcupada() {
        AtomicInteger calls = new AtomicInteger();
        List<CitySightsService.Sight> found = wiki("pt", 2, calls).sights(-3.73, -38.52);
        assertEquals(3, calls.get());
        assertEquals("https://pt.wikipedia.org/wiki/Theatro", found.get(0).page());
    }

    @Test
    void umIdiomaForaDoArNaoDerrubaOOutro() {
        List<CitySightsService.Sight> found = wiki("pt", 99, new AtomicInteger()).sights(-3.73, -38.52);
        assertEquals("https://en.wikipedia.org/wiki/Theatro", found.get(0).page());
    }

    @Test
    void creditoSemHtml() throws Exception {
        JsonNode meta = json("{'Artist':{'value':'<a href=x>Ana Lima</a>'},'LicenseShortName':{'value':'CC BY-SA 4.0'}}");
        assertEquals("Ana Lima, CC BY-SA 4.0", CitySightsService.credit(meta));
    }
}
