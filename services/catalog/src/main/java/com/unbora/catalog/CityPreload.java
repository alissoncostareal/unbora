package com.unbora.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipInputStream;

/**
 * Traz as cidades dos paises escolhidos antes de alguem buscar, da maior para a menor. O resto do mundo continua
 * entrando na primeira busca. A lista de cidades e a da GeoNames, que cobre todos os paises.
 */
@Service
class CityPreload {

    private static final Logger log = LoggerFactory.getLogger(CityPreload.class);
    /** Sobra espaco para as regioes que as pessoas buscam, e a limpeza nunca apaga o que acabou de entrar aqui. */
    static final long STOP_AT_PLACES = RegionCleanup.MAX_PLACES * 8 / 10;
    /** Bairros e povoados extintos nao sao cidades. */
    private static final Set<String> NOT_CITIES = Set.of("PPLX", "PPLQ", "PPLH", "PPLW");

    record City(String country, String name, Region point, long population) {
    }

    private final List<String> countries;
    private final String citiesUrl;
    private final OsmImporter importer;
    private final PlaceRepository repository;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private List<City> cities = List.of();
    private int next;

    CityPreload(@Value("${catalog.preload-countries:}") List<String> countries, @Value("${catalog.cities-url}") String citiesUrl,
                OsmImporter importer, PlaceRepository repository) {
        this.countries = countries.stream().map(String::strip).filter(country -> !country.isEmpty()).toList();
        this.citiesUrl = citiesUrl;
        this.importer = importer;
        this.repository = repository;
    }

    /** Uma cidade por vez, e so quando ninguem espera por outra: os servidores do mapa aberto sao publicos. */
    @Scheduled(initialDelayString = "PT3M", fixedDelayString = "PT3M")
    void importNext() throws InterruptedException {
        if (countries.isEmpty() || importer.isBusy() || repository.estimatedPlaces() >= STOP_AT_PLACES) return;
        if (cities.isEmpty()) {
            try {
                cities = download();
                log.info("{} cidades para trazer de {}", cities.size(), countries);
            } catch (IOException e) {
                log.warn("Lista de cidades indisponivel: {}", e.getMessage());
                return;
            }
        }
        while (next < cities.size()) {
            City city = cities.get(next++);
            if (repository.isCovered(city.point())) continue;
            importer.importInBackground(city.point(), city.name());
            return;
        }
        // proxima volta: so sobram as que falharam e as que a limpeza tirou
        next = 0;
    }

    private List<City> download() throws IOException, InterruptedException {
        HttpResponse<InputStream> response = http.send(HttpRequest.newBuilder(URI.create(citiesUrl))
                .timeout(Duration.ofMinutes(2)).header("User-Agent", "unbora-catalog/1.0").build(), HttpResponse.BodyHandlers.ofInputStream());
        try (ZipInputStream zip = new ZipInputStream(response.body())) {
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
            if (zip.getNextEntry() == null) throw new IOException("arquivo vazio");
            return parse(new BufferedReader(new InputStreamReader(zip, StandardCharsets.UTF_8)), countries);
        }
    }

    /** Na ordem dos paises pedidos e, em cada um, da cidade maior para a menor. */
    static List<City> parse(BufferedReader lines, List<String> countries) throws IOException {
        List<City> found = new ArrayList<>();
        for (String line = lines.readLine(); line != null; line = lines.readLine()) {
            String[] field = line.split("\t", -1);
            if (field.length < 15 || !countries.contains(field[8]) || NOT_CITIES.contains(field[7])) continue;
            found.add(new City(field[8], field[1], new Region(Double.parseDouble(field[4]), Double.parseDouble(field[5])),
                    field[14].isEmpty() ? 0 : Long.parseLong(field[14])));
        }
        found.sort(Comparator.comparingInt((City city) -> countries.indexOf(city.country()))
                .thenComparing(Comparator.comparingLong(City::population).reversed()));
        return List.copyOf(found);
    }
}
