package com.unbora.catalog;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Roda no CI, num Postgres vazio. Apaga as tabelas do catalogo: nunca apontar para um banco em uso. */
@EnabledIfEnvironmentVariable(named = "CATALOG_TEST_DB_URL", matches = ".+")
class PlaceRepositoryTest {

    private static final double LAT = 35.66;
    private static final double LNG = 139.70;
    private static final int CITY_SIZE = 40_000;

    private static JdbcTemplate jdbc;
    private static PlaceRepository repository;

    @BeforeAll
    static void connect() {
        String url = System.getenv("CATALOG_TEST_DB_URL");
        DriverManagerDataSource source = new DriverManagerDataSource(url, "postgres", "postgres");
        new ResourceDatabasePopulator(new ClassPathResource("schema.sql")).execute(source);
        jdbc = new JdbcTemplate(new SingleConnectionDataSource(url, "postgres", "postgres", true));
        repository = new PlaceRepository(jdbc);
    }

    @BeforeEach
    void empty() {
        jdbc.execute("TRUNCATE catalog_place, catalog_region");
    }

    /** A escolha feita no banco tem de dar a mesma lista que carregar a cidade inteira e ordenar aqui. */
    @Test
    void oBancoEscolheOsMesmosLugaresQueORanker() {
        repository.upsert(bigCity());
        jdbc.update("UPDATE catalog_place SET photo_url = 'https://x.com/a.jpg' WHERE website IS NOT NULL AND right(id, 1) IN ('1', '2', '3')");
        jdbc.execute("ANALYZE catalog_place");

        long before = 0;
        long after = 0;
        for (String query : List.of("", "melhores cafeterias", "pizza", "bares com musica", "melhores restaurantes", "sushi", "Coco Bambu",
                "parques e natureza", "balada noturna", "São João", "açaí", "tapioca", "xyzabc", "café coração", "barato", "fast food")) {
            for (double radius : new double[]{15, 3, 0.5}) {
                long start = System.nanoTime();
                List<Place> expected = Ranker.rank(repository.around(LAT, LNG, radius), query, LAT, LNG, radius, 50);
                long middle = System.nanoTime();
                List<Place> best = repository.best(LAT, LNG, radius, Ranker.request(query), 200);
                List<Place> actual = Ranker.rank(best, query, LAT, LNG, radius, 50);
                after += System.nanoTime() - middle;
                before += middle - start;
                assertTrue(best.size() <= 200);
                assertEquals(expected, actual, "'" + query + "' em " + radius + " km");
            }
        }
        System.out.printf("Busca em %d lugares: %d ms carregando tudo, %d ms escolhendo no banco%n",
                CITY_SIZE, before / 48 / 1_000_000, after / 48 / 1_000_000);
    }

    @Test
    void refazerARegiaoSoRegravaOQueMudou() {
        List<Place> city = bigCity().subList(0, 1000);
        Place linked = city.stream().filter(place -> place.social() == null).findFirst().orElseThrow();
        repository.upsert(city);
        jdbc.update("UPDATE catalog_place SET social = 'https://www.instagram.com/da_overture' WHERE id = ?", linked.id());
        List<String> versions = versions();

        repository.upsert(city);
        assertEquals(versions, versions(), "nada mudou, nada foi regravado");
        assertEquals("https://www.instagram.com/da_overture", repository.social(linked.id()).orElseThrow());

        Place old = city.get(1);
        repository.upsert(List.of(new Place(old.id(), old.city(), "Nome novo", old.type(), old.cuisine(), old.address(), old.latitude(),
                old.longitude(), old.openingHours(), old.website(), null, null, null, old.social(), old.wikidata())));
        assertEquals("Nome novo", jdbc.queryForObject("SELECT name FROM catalog_place WHERE id = ?", String.class, old.id()));
    }

    @Test
    void aCidadeVizinhaNaoTrocaONomeDaCidadeDoLugar() {
        Place place = new Place("osm-node-1", "Fortaleza", "Bar", "bar", null, "Rua A - Fortaleza", -3.7, -38.6, null, null, null, null, null, null, null);
        repository.upsert(List.of(place));
        List<String> versions = versions();
        repository.upsert(List.of(new Place(place.id(), "Caucaia", "Bar", "bar", null, "Rua A - Caucaia", -3.7, -38.6, null, null, null, null, null, null, null)));
        assertEquals(versions, versions());
    }

    @Test
    void aRegiaoVizinhaCobreOPontoPerto() {
        repository.markImported("-3.7,-38.5", 1, 2);
        assertTrue(repository.isCovered(new Region(-3.72, -38.56)));
        assertFalse(repository.isCovered(new Region(-3.72, -38.64)));
    }

    @Test
    void aLimpezaComecaPelaRegiaoUsadaHaMaisTempo() {
        repository.markImported("1.0,1.0", 1, 2);
        repository.markImported("2.0,2.0", 1, 2);
        repository.markImported("3.0,3.0", 1, 2);
        jdbc.update("UPDATE catalog_region SET used_at = now() - interval '400 days' WHERE cell = '2.0,2.0'");
        jdbc.update("UPDATE catalog_region SET used_at = now() - interval '10 days' WHERE cell = '1.0,1.0'");

        assertEquals(List.of("2.0,2.0"), repository.idleRegions(365, 50));
        assertEquals(List.of("2.0,2.0", "1.0,1.0"), repository.idleRegions(1, 50));
        assertFalse(repository.estimatedPlaces() < 0);
    }

    private static List<String> versions() {
        return jdbc.queryForList("SELECT id || ' ' || xmin || ' ' || ctid FROM catalog_place ORDER BY id", String.class);
    }

    private static List<Place> bigCity() {
        Random random = new Random(7);
        String[] names = {"Café", "Coração", "São João", "Pizzaria", "Coco Bambu", "Açaí", "Bar do Zé", "Tapioca", "東京", "Barato", "Jardim", "Sushi"};
        String[] types = {"restaurant", "cafe", "bar", "night_club", "ice_cream_shop", "fast_food_restaurant", "park", "museum"};
        String[] cuisines = {null, "pizza", "sushi;japanese", "fast_food", "açaí"};
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < CITY_SIZE; i++) {
            places.add(new Place("osm-node-" + i, "Toquio", names[random.nextInt(names.length)] + " " + names[random.nextInt(names.length)] + " " + i,
                    types[random.nextInt(types.length)], cuisines[random.nextInt(cuisines.length)],
                    random.nextInt(3) == 0 ? null : random.nextBoolean() ? "Rua A, 10 - Toquio" : "Rua A",
                    LAT + random.nextDouble(-0.16, 0.16), LNG + random.nextDouble(-0.19, 0.19),
                    random.nextBoolean() ? "Mo-Su 10:00-22:00" : null, random.nextInt(3) == 0 ? "https://site" + i + ".com" : null,
                    null, null, null, random.nextInt(3) == 0 ? "https://www.instagram.com/p" + i : null, null));
        }
        return places;
    }
}
