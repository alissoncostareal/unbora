package com.unbora.catalog;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
class PlaceRepository {

    private final JdbcTemplate jdbc;

    PlaceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Lugares num quadrado em volta do ponto, em qualquer pais. O raio exato fica com o Ranker. */
    List<Place> around(double lat, double lng, double radiusKm) {
        double dLat = radiusKm / 111.0;
        double dLng = radiusKm / (111.0 * Math.max(0.1, Math.cos(Math.toRadians(lat))));
        return jdbc.query("""
                SELECT id, city, name, type, cuisine, address, latitude, longitude, opening_hours, website
                FROM catalog_place WHERE latitude BETWEEN ? AND ? AND longitude BETWEEN ? AND ?
                """, (rs, row) -> new Place(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getDouble(7), rs.getDouble(8), rs.getString(9), rs.getString(10)),
                lat - dLat, lat + dLat, lng - dLng, lng + dLng);
    }

    boolean isImported(String cell) {
        return jdbc.queryForObject("SELECT count(*) FROM catalog_region WHERE cell = ?", Integer.class, cell) > 0;
    }

    void markImported(String cell, int places) {
        jdbc.update("""
                INSERT INTO catalog_region (cell, places) VALUES (?, ?)
                ON CONFLICT (cell) DO UPDATE SET places = excluded.places, imported_at = now()
                """, cell, places);
    }

    void upsert(List<Place> places) {
        jdbc.batchUpdate("""
                INSERT INTO catalog_place (id, city, name, type, cuisine, address, latitude, longitude, opening_hours, website)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE SET
                  city = excluded.city, name = excluded.name, type = excluded.type, cuisine = excluded.cuisine,
                  address = excluded.address, latitude = excluded.latitude, longitude = excluded.longitude,
                  opening_hours = excluded.opening_hours, website = excluded.website, updated_at = now()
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
        });
    }
}
