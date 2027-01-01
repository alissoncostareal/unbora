package com.unbora.catalog;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
class PlaceRepository {

    private static final String COLUMNS = "id, city, name, type, cuisine, address, latitude, longitude, opening_hours, website, "
            + "photo_url, photo_credit, photo_page, social, wikidata";
    private static final RowMapper<Place> PLACE = (rs, row) -> new Place(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
            rs.getString(5), rs.getString(6), rs.getDouble(7), rs.getDouble(8), rs.getString(9), rs.getString(10),
            rs.getString(11), rs.getString(12), rs.getString(13), rs.getString(14), rs.getString(15));

    private final JdbcTemplate jdbc;

    PlaceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Lugares num quadrado em volta do ponto, em qualquer pais. O raio exato fica com o Ranker. */
    List<Place> around(double lat, double lng, double radiusKm) {
        double dLat = radiusKm / 111.0;
        double dLng = radiusKm / (111.0 * Math.max(0.1, Math.cos(Math.toRadians(lat))));
        return jdbc.query("SELECT " + COLUMNS + " FROM catalog_place WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?",
                PLACE, lat - dLat, lat + dLat, lng - dLng, lng + dLng);
    }

    /**
     * Os melhores lugares do raio para o pedido, ja escolhidos no banco. Uma capital tem dezenas de milhares de
     * lugares, e traze-los todos a cada busca enche a memoria. A conta e a mesma do Ranker, que da a ordem final.
     */
    List<Place> best(double lat, double lng, double radiusKm, Ranker.Request request, int limit) {
        double dLat = radiusKm / 111.0;
        double shrink = Math.cos(Math.toRadians(lat));
        double dLng = radiusKm / (111.0 * Math.max(0.1, shrink));
        String mentions = request.names().isEmpty() ? "?::text IS NULL" : "words LIKE ANY (string_to_array(?, '|'))";
        String patterns = request.names().isEmpty() ? "" : "% " + String.join("%|% ", request.names()) + "%";
        return jdbc.query("""
                SELECT %1$s FROM (
                  SELECT %1$s, %2$s AS mentioned, type = ANY (string_to_array(?, '|')) AS wanted,
                         sqrt(power((latitude - ?) * 111.0, 2) + power((longitude - ?) * 111.0 * ?, 2)) AS km
                  FROM catalog_place WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?) near
                WHERE km <= ? AND (wanted OR mentioned OR ?)
                ORDER BY (NOT wanted AND mentioned AND ?) DESC,
                  CASE WHEN wanted THEN 10 ELSE 0 END + CASE WHEN mentioned THEN 5 ELSE 0 END
                  + CASE WHEN opening_hours IS NOT NULL THEN 2 ELSE 0 END + CASE WHEN website IS NOT NULL THEN 2 ELSE 0 END
                  + CASE WHEN photo_url IS NOT NULL THEN 2 ELSE 0 END + CASE WHEN social IS NOT NULL THEN 1 ELSE 0 END
                  + CASE WHEN address LIKE '%%,%%' THEN 1 ELSE 0 END - km * 0.3 DESC, name LIMIT ?
                """.formatted(COLUMNS, mentions), PLACE, patterns, String.join("|", request.types()), lat, lng, shrink,
                lat - dLat, lat + dLat, lng - dLng, lng + dLng, radiusKm, request.types().isEmpty(), request.types().isEmpty(), limit);
    }

    /** O que se sabe da foto de um lugar. "due" diz se esta na hora de visitar o site (de novo). */
    record PhotoState(String website, Photo photo, boolean due) {}

    Optional<PhotoState> photoState(String id) {
        return jdbc.query("""
                SELECT website, photo_url, photo_credit, photo_page,
                       photo_credit IS NULL AND (photo_checked_at IS NULL OR photo_checked_at < now() - interval '30 days')
                FROM catalog_place WHERE id = ?
                """, (rs, row) -> new PhotoState(rs.getString(1),
                rs.getString(2) == null ? null : new Photo(rs.getString(2), rs.getString(3), rs.getString(4)), rs.getBoolean(5)), id).stream().findFirst();
    }

    /** Vale para todos os lugares do mesmo site: uma visita so. Foto da Wikimedia, com credito, nao e trocada. */
    void savePhoto(String website, String photoUrl) {
        jdbc.update("""
                UPDATE catalog_place SET photo_url = CASE WHEN photo_credit IS NULL THEN ? ELSE photo_url END,
                  photo_checked_at = now() WHERE website = ?
                """, photoUrl, website);
    }

    /** Sites que ninguem visitou ainda. Primeiro os de lugares com horario, que o app mostra antes. */
    List<String> unseenSites(int limit) {
        return jdbc.queryForList("""
                SELECT website FROM catalog_place WHERE website IS NOT NULL AND photo_checked_at IS NULL
                GROUP BY website ORDER BY bool_or(opening_hours IS NOT NULL) DESC, max(updated_at) DESC LIMIT ?
                """, String.class, limit);
    }

    /** Itens do Wikidata ainda sem consulta, ou consultados ha mais de 90 dias sem achar foto. */
    List<String> wikidataToCheck(List<String> withoutTypes, int limit) {
        List<Object> args = new ArrayList<>(withoutTypes);
        args.add(limit);
        return jdbc.queryForList("""
                SELECT DISTINCT wikidata FROM catalog_place WHERE wikidata IS NOT NULL AND photo_credit IS NULL
                  AND (wikidata_checked_at IS NULL OR wikidata_checked_at < now() - interval '90 days')
                  AND type NOT IN (%s) LIMIT ?
                """.formatted(String.join(",", Collections.nCopies(withoutTypes.size(), "?"))), String.class, args.toArray());
    }

    void saveWikiPhoto(String wikidata, Photo photo, List<String> withoutTypes) {
        List<Object> args = new ArrayList<>(List.of(photo.url(), photo.credit(), photo.page(), wikidata));
        args.addAll(withoutTypes);
        jdbc.update("""
                UPDATE catalog_place SET photo_url = ?, photo_credit = ?, photo_page = ?
                WHERE wikidata = ? AND type NOT IN (%s)
                """.formatted(String.join(",", Collections.nCopies(withoutTypes.size(), "?"))), args.toArray());
    }

    void markWikidataChecked(List<String> items) {
        jdbc.batchUpdate("UPDATE catalog_place SET wikidata_checked_at = now() WHERE wikidata = ?", items, 100,
                (ps, item) -> ps.setString(1, item));
    }

    record OldRegion(String cell, String city) {}

    record Name(String name, String city) {}

    Optional<Name> name(String id) {
        return jdbc.query("SELECT name, city FROM catalog_place WHERE id = ?", (rs, row) -> new Name(rs.getString(1), rs.getString(2)), id)
                .stream().findFirst();
    }

    Optional<String> social(String id) {
        return jdbc.queryForList("SELECT social FROM catalog_place WHERE id = ? AND social IS NOT NULL", String.class, id).stream().findFirst();
    }

    /** Ao acaso: uma regiao que falha sempre nao pode segurar as outras. A cidade e a mais comum em volta do centro. */
    Optional<OldRegion> outdatedRegion(int version) {
        return regionWithCity("SELECT cell FROM catalog_region WHERE import_version < ? ORDER BY random() LIMIT 1", version);
    }

    Optional<OldRegion> regionWithoutOverture(Set<String> except) {
        return regionWithCity("SELECT cell FROM catalog_region WHERE overture_at IS NULL AND cell <> ALL (string_to_array(?, ' ')) ORDER BY used_at DESC LIMIT 1",
                String.join(" ", except));
    }

    private Optional<OldRegion> regionWithCity(String oneRegion, Object argument) {
        return jdbc.query("""
                SELECT r.cell, (
                    SELECT p.city FROM catalog_place p
                    WHERE p.latitude BETWEEN split_part(r.cell, ',', 1)::float8 - 0.1 AND split_part(r.cell, ',', 1)::float8 + 0.1
                      AND p.longitude BETWEEN split_part(r.cell, ',', 2)::float8 - 0.1 AND split_part(r.cell, ',', 2)::float8 + 0.1
                    GROUP BY p.city ORDER BY count(*) DESC LIMIT 1)
                FROM (%s) r
                """.formatted(oneRegion), (rs, row) -> new OldRegion(rs.getString(1), rs.getString(2) == null ? "" : rs.getString(2)), argument)
                .stream().findFirst();
    }

    /** O site nao respondeu: mantem a foto que havia e tenta de novo amanha. */
    void postponePhotoCheck(String website) {
        jdbc.update("UPDATE catalog_place SET photo_checked_at = now() - interval '29 days' WHERE website = ?", website);
    }

    boolean isImported(String cell) {
        return jdbc.queryForObject("SELECT count(*) FROM catalog_region WHERE cell = ?", Integer.class, cell) > 0;
    }

    /** A regiao do ponto, ou uma vizinha que o cobre do mesmo jeito, ja foi importada. */
    boolean isCovered(Region point) {
        return jdbc.queryForObject("SELECT count(*) FROM catalog_region WHERE cell = ANY (string_to_array(?, ' '))", Integer.class,
                String.join(" ", point.coveringCells())) > 0;
    }

    /** Anota o uso no maximo uma vez por dia, para uma busca nao virar uma gravacao. */
    void markUsed(String cell) {
        jdbc.update("UPDATE catalog_region SET used_at = now() WHERE cell = ? AND used_at < now() - interval '1 day'", cell);
    }

    /** As regioes usadas ha mais tempo; com "days", so as paradas ha mais do que isso. */
    List<String> idleRegions(int days, int limit) {
        return jdbc.queryForList("SELECT cell FROM catalog_region WHERE used_at < now() - make_interval(days => ?) ORDER BY used_at, cell LIMIT ?",
                String.class, days, limit);
    }

    /** Estimativa do proprio Postgres: contar milhoes de linhas a cada hora seria caro. */
    long estimatedPlaces() {
        return jdbc.queryForObject("SELECT coalesce(max(n_live_tup), 0) FROM pg_stat_user_tables WHERE relname = 'catalog_place'", Long.class);
    }

    /** Apaga a regiao e os lugares dela, menos os que tambem estao no alcance de uma regiao que fica. */
    @Transactional
    public int dropRegion(String cell) {
        Region center = Region.ofCell(cell);
        double dLat = Region.IMPORT_RADIUS_KM / 111.0;
        double dLng = dLat / Math.max(0.1, Math.cos(Math.toRadians(center.lat())));
        jdbc.update("DELETE FROM catalog_region WHERE cell = ?", cell);
        return jdbc.update("""
                WITH kept AS MATERIALIZED (
                  SELECT lat, lng FROM (SELECT split_part(cell, ',', 1)::float8 AS lat, split_part(cell, ',', 2)::float8 AS lng FROM catalog_region) r
                  WHERE abs(lat - ?) <= ? AND abs(lng - ?) <= ?)
                DELETE FROM catalog_place p
                WHERE p.latitude BETWEEN ? AND ? AND p.longitude BETWEEN ? AND ?
                  AND NOT EXISTS (SELECT 1 FROM kept WHERE abs(p.latitude - kept.lat) <= ? AND abs(p.longitude - kept.lng) <= ?)
                """, center.lat(), 2 * dLat, center.lng(), 2 * dLng,
                center.lat() - dLat, center.lat() + dLat, center.lng() - dLng, center.lng() + dLng, dLat, dLng);
    }

    void markImported(String cell, int places, int version) {
        jdbc.update("""
                INSERT INTO catalog_region (cell, places, import_version) VALUES (?, ?, ?)
                ON CONFLICT (cell) DO UPDATE SET places = excluded.places, imported_at = now(), import_version = excluded.import_version
                """, cell, places, version);
    }

    /** Lugares novos e links que faltavam entram juntos com a marca da regiao. */
    @Transactional
    public void saveOverture(String cell, OvertureImporter.Merge merge) {
        upsert(merge.added());
        jdbc.batchUpdate("UPDATE catalog_place SET website = coalesce(website, ?), social = coalesce(social, ?) WHERE id = ?",
                merge.linked(), 500, (ps, p) -> {
            ps.setString(1, p.website());
            ps.setString(2, p.social());
            ps.setString(3, p.id());
        });
        jdbc.update("UPDATE catalog_region SET overture_at = now() WHERE cell = ?", cell);
    }

    /**
     * Um lugar entre duas cidades fica com a primeira que o trouxe; senao, cada importacao vizinha trocaria o nome.
     * Site ou rede social que o OpenStreetMap nao tem ficam como estavam: podem ter vindo da Overture.
     */
    void upsert(List<Place> places) {
        jdbc.batchUpdate("""
                INSERT INTO catalog_place (id, city, name, type, cuisine, address, latitude, longitude, opening_hours, website, wikidata, social, source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                  name = excluded.name, type = excluded.type, cuisine = excluded.cuisine,
                  address = CASE WHEN catalog_place.city = excluded.city THEN excluded.address ELSE coalesce(catalog_place.address, excluded.address) END, latitude = excluded.latitude, longitude = excluded.longitude,
                  opening_hours = excluded.opening_hours, website = coalesce(excluded.website, catalog_place.website), social = coalesce(excluded.social, catalog_place.social), wikidata = excluded.wikidata, updated_at = now(),
                  photo_url = CASE WHEN CASE WHEN catalog_place.photo_credit IS NULL
                      THEN catalog_place.website IS NOT DISTINCT FROM coalesce(excluded.website, catalog_place.website)
                      ELSE catalog_place.wikidata IS NOT DISTINCT FROM excluded.wikidata END THEN catalog_place.photo_url END,
                  photo_credit = CASE WHEN catalog_place.wikidata IS NOT DISTINCT FROM excluded.wikidata THEN catalog_place.photo_credit END,
                  photo_page = CASE WHEN catalog_place.wikidata IS NOT DISTINCT FROM excluded.wikidata THEN catalog_place.photo_page END,
                  wikidata_checked_at = CASE WHEN catalog_place.wikidata IS NOT DISTINCT FROM excluded.wikidata THEN catalog_place.wikidata_checked_at END,
                  photo_checked_at = CASE WHEN catalog_place.website IS NOT DISTINCT FROM coalesce(excluded.website, catalog_place.website) THEN catalog_place.photo_checked_at END
                -- linha igual nao e regravada: refazer uma regiao quase nao mexe no banco
                WHERE (catalog_place.name, catalog_place.type, catalog_place.cuisine, catalog_place.address,
                    catalog_place.latitude, catalog_place.longitude, catalog_place.opening_hours, catalog_place.website, catalog_place.social, catalog_place.wikidata)
                  IS DISTINCT FROM (excluded.name, excluded.type, excluded.cuisine,
                    CASE WHEN catalog_place.city = excluded.city THEN excluded.address ELSE coalesce(catalog_place.address, excluded.address) END,
                    excluded.latitude, excluded.longitude, excluded.opening_hours, coalesce(excluded.website, catalog_place.website),
                    coalesce(excluded.social, catalog_place.social), excluded.wikidata)
                """, places, 500, (ps, p) -> {
            ps.setString(1, p.id());
            ps.setString(2, p.city());
            ps.setString(3, p.name());
            ps.setString(4, p.type());
            ps.setString(5, p.cuisine());
            ps.setString(6, p.address());
            ps.setDouble(7, p.latitude());
            ps.setDouble(8, p.longitude());
            ps.setString(9, p.openingHours());
            ps.setString(10, p.website());
            ps.setString(11, p.wikidata());
            ps.setString(12, p.social());
            ps.setString(13, p.id().startsWith("ovt-") ? "overture" : "osm");
        });
    }
}
