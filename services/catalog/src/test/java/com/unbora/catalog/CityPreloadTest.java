package com.unbora.catalog;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityPreloadTest {

    @Test
    void paisesNaOrdemPedidaECidadesDaMaiorParaAMenor() throws IOException {
        String file = String.join("\n", city("Lisboa", "PPLC", "PT", "517802"), city("Mossoro", "PPL", "BR", "264577"),
                city("Povoado", "PPL", "BR", ""), city("Sao Paulo", "PPLA", "BR", "12400232"), city("Bairro", "PPLX", "BR", "900000"),
                city("Toquio", "PPLC", "JP", "9733276"));
        List<CityPreload.City> cities = CityPreload.parse(new BufferedReader(new StringReader(file)), List.of("BR", "PT"));
        assertEquals(List.of("Sao Paulo", "Mossoro", "Povoado", "Lisboa"), cities.stream().map(CityPreload.City::name).toList());
    }

    @Test
    void coberturaFuncionaNasBordasDoMapa() {
        assertEquals("0.0,180.0", new Region(0.01, 179.99).coveringCells().getFirst());
        assertTrue(new Region(-90, -180).coveringCells().contains("-90.0,-180.0"));
    }

    private static String city(String name, String kind, String country, String population) {
        return String.join("\t", "1", name, name, "", "-3.7", "-38.5", "P", kind, country, "", "", "", "", "", population, "", "", "", "");
    }
}
