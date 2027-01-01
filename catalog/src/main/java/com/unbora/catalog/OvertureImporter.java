package com.unbora.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Completa cada regiao importada do OpenStreetMap com os lugares, sites e redes sociais da Overture. */
@Service
class OvertureImporter {

    private static final Logger log = LoggerFactory.getLogger(OvertureImporter.class);
    /** Lugares novos por regiao: uma capital tem mais de 7.000, e o banco precisa continuar pequeno. */
    static final int MAX_NEW = 4000;
    private static final double SAME_KM = 0.2;
    private static final long RETRY_MS = 30 * 60_000;

    /** O que muda no banco: lugares que faltavam, e links para os que ja estavam la. */
    record Merge(List<Place> added, List<Place> linked) {
    }

    private final Overture overture;
    private final PlaceRepository repository;
    private final Map<String, Long> failed = new HashMap<>();

    OvertureImporter(Overture overture, PlaceRepository repository) {
        this.overture = overture;
        this.repository = repository;
    }

    /** Uma regiao por vez, a mais usada primeiro. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT15S")
    void importNext() {
        long now = System.currentTimeMillis();
        failed.values().removeIf(until -> until < now);
        repository.regionWithoutOverture(failed.keySet()).ifPresent(region -> {
            try {
                Region center = Region.ofCell(region.cell());
                Merge merge = merge(repository.around(center.lat(), center.lng(), Region.IMPORT_RADIUS_KM + 1),
                        overture.around(center, region.city()), region.city());
                repository.saveOverture(region.cell(), merge);
                log.info("Regiao {}: {} lugares novos e {} com links da Overture", region.cell(), merge.added().size(), merge.linked().size());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                log.warn("Overture falhou na regiao {}: {}", region.cell(), e.getMessage());
                failed.put(region.cell(), now + RETRY_MS);
            }
        });
    }

    /** O mesmo lugar nas duas bases vira um so: o nosso fica, com o site e a rede social que faltarem. */
    static Merge merge(List<Place> ours, List<Place> theirs, String city) {
        Map<Long, List<Place>> near = new HashMap<>();
        for (Place place : ours) near.computeIfAbsent(square(place, 0, 0), key -> new ArrayList<>()).add(place);
        List<Place> added = new ArrayList<>();
        List<Place> linked = new ArrayList<>();
        for (Place place : theirs) {
            Place twin = twin(near, place, city);
            if (twin == null) {
                if (added.size() == MAX_NEW) continue;
                added.add(place);
                near.computeIfAbsent(square(place, 0, 0), key -> new ArrayList<>()).add(place);
            } else if (twin.website() == null && place.website() != null || twin.social() == null && place.social() != null) {
                linked.add(new Place(twin.id(), twin.city(), twin.name(), twin.type(), null, null, twin.latitude(), twin.longitude(),
                        null, place.website(), null, null, null, place.social(), null));
            }
        }
        return new Merge(added, linked);
    }

    private static Place twin(Map<Long, List<Place>> near, Place place, String city) {
        Place best = null;
        double bestKm = SAME_KM;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (Place other : near.getOrDefault(square(place, dy, dx), List.of())) {
                    double km = Ranker.distanceKm(place.latitude(), place.longitude(), other);
                    if (km <= bestKm && PlaceNames.same(other.name(), place.name(), city)) {
                        best = other;
                        bestKm = km;
                    }
                }
            }
        }
        return best;
    }

    /** Quadrados de pelo menos 200 m de lado: o par esta no proprio quadrado ou num vizinho. */
    private static long square(Place place, int dy, int dx) {
        double size = SAME_KM / 111.0;
        long y = (long) Math.floor(place.latitude() / size) + dy;
        double shrink = Math.max(0.1, Math.cos(Math.toRadians(Math.floor(place.latitude()))));
        long x = (long) Math.floor(place.longitude() * shrink / size) + dx;
        return y * 1_000_003L + x;
    }
}
