package com.unbora.api.domain.photo;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PlaceUploadRepository extends JpaRepository<PlaceUpload, String> {

    Optional<PlaceUpload> findFirstByPlaceIdAndStatusOrderByCreatedAtDesc(String placeId, String status);

    long countByUserIdAndCreatedAtAfter(String userId, Instant since);

    boolean existsByHash(String hash);

    List<PlaceUpload> findByUserId(String userId);

    /** O que espera decisao: as novas e as publicadas que alguem denunciou, estas primeiro. */
    @Query("SELECT u FROM PlaceUpload u WHERE u.status = 'PENDING' OR (u.status = 'APPROVED' AND u.reporters <> '') "
            + "ORDER BY CASE WHEN u.reporters <> '' THEN 0 ELSE 1 END, u.createdAt")
    List<PlaceUpload> waiting(Limit limit);
}
