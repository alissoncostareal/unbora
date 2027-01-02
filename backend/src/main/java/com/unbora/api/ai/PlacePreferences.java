package com.unbora.api.ai;

import com.unbora.api.activity.ActivityLog;
import com.unbora.api.activity.RecommendationEvent;
import com.unbora.api.ai.dto.RecommendationFeedbackDto;
import com.unbora.api.common.exception.ApiException;
import com.unbora.api.common.security.InputSanitizer;
import com.unbora.api.domain.place.DismissedPlace;
import com.unbora.api.domain.place.DismissedPlaceRepository;
import com.unbora.api.domain.place.UserPlaceLike;
import com.unbora.api.domain.place.UserPlaceLikeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** O que a pessoa curtiu, recusou e avaliou. */
@Service
public class PlacePreferences {

    private static final Logger log = LoggerFactory.getLogger(PlacePreferences.class);

    private final DismissedPlaceRepository dismissedPlaceRepository;
    private final UserPlaceLikeRepository userPlaceLikeRepository;
    private final ActivityLog activityLog;

    public PlacePreferences(DismissedPlaceRepository dismissedPlaceRepository, UserPlaceLikeRepository userPlaceLikeRepository,
                            ActivityLog activityLog) {
        this.dismissedPlaceRepository = dismissedPlaceRepository;
        this.userPlaceLikeRepository = userPlaceLikeRepository;
        this.activityLog = activityLog;
    }

    public void processFeedback(RecommendationFeedbackDto feedback) {
        Integer stars = feedback.stars();
        if ("RATE".equalsIgnoreCase(feedback.action()) && (stars == null || stars < 1 || stars > 5)) {
            throw ApiException.badRequest("Avaliação deve ter de 1 a 5 estrelas");
        }

        String placeName = InputSanitizer.sanitizeText(feedback.placeName(), 200);
        String placeId = InputSanitizer.sanitizePlaceId(feedback.placeId(), 150);
        String userId = InputSanitizer.sanitizePlaceId(feedback.userId(), 100);
        String humor = InputSanitizer.sanitizeText(feedback.humor(), 100);
        String sentir = InputSanitizer.sanitizeText(feedback.sentir(), 500);
        String categoryTag = InputSanitizer.sanitizeText(feedback.categoryTag(), 100);
        String comment = InputSanitizer.sanitizeText(feedback.comment(), 1000);

        log.info("[AI Feedback] Feedback recebido para '{}': Ação={}, Estrelas={}, Humor={}, Sentir={}, PlaceId={}",
                placeName, feedback.action(), stars, humor, sentir, placeId);
        if ("DISLIKE".equalsIgnoreCase(feedback.action())) {
            rememberDismissal(userId, placeId, placeName);
        } else if ("LIKE".equalsIgnoreCase(feedback.action())) {
            saveUserLike(userId, placeId, placeName, categoryTag, null, null);
        } else if ("UNLIKE".equalsIgnoreCase(feedback.action())) {
            removeUserLike(userId, placeId);
        }

        if (stars != null) {
            String starTag = "stars=" + stars;
            comment = comment == null || comment.isBlank() ? starTag : starTag + " | " + comment;
        }
        if (placeId != null && !placeId.isBlank()) {
            String idTag = "placeId=" + placeId;
            comment = comment == null || comment.isBlank() ? idTag : comment + " | " + idTag;
        }

        activityLog.publishRecommendation(new RecommendationEvent(
                "FEEDBACK_" + (feedback.action() != null ? feedback.action().toUpperCase() : "LIKE"),
                humor,
                sentir,
                List.of(categoryTag != null ? categoryTag : ""),
                comment,
                "Global",
                1,
                placeName,
                Instant.now()
        ));
    }

    private void saveUserLike(String userId, String placeId, String placeName, String placeType, String city, String imageUrl) {
        if (userId == null || userId.isBlank() || placeId == null || placeId.isBlank()) return;
        try {
            if (!userPlaceLikeRepository.existsByUserIdAndPlaceId(userId.trim(), placeId.trim())) {
                UserPlaceLike like = new UserPlaceLike(
                        UUID.randomUUID().toString(),
                        userId.trim(),
                        placeId.trim(),
                        placeName != null ? placeName.trim() : "Local",
                        placeType,
                        city,
                        imageUrl
                );
                userPlaceLikeRepository.save(like);
            }
        } catch (Exception e) {
            log.debug("[UserLike] Falha ao registrar curtida: {}", e.getMessage());
        }
    }

    private void removeUserLike(String userId, String placeId) {
        if (userId == null || userId.isBlank() || placeId == null || placeId.isBlank()) return;
        try {
            userPlaceLikeRepository.deleteByUserIdAndPlaceId(userId.trim(), placeId.trim());
        } catch (Exception e) {
            log.debug("[UserLike] Falha ao remover curtida: {}", e.getMessage());
        }
    }

    public List<UserPlaceLike> getUserLikes(String userId) {
        if (userId == null || userId.isBlank()) return List.of();
        return userPlaceLikeRepository.findByUserIdOrderByCreatedAtDesc(userId.trim());
    }

    public List<String> dismissedKeys(String userId) {
        return new ArrayList<>(loadDismissed(userId));
    }

    Set<String> loadDismissed(String userId) {
        if (userId == null || userId.isBlank()) return new HashSet<>();
        Set<String> keys = new HashSet<>();
        for (DismissedPlace row : dismissedPlaceRepository.findByUserId(userId.trim())) {
            if (row.getPlaceKey() != null && !row.getPlaceKey().isBlank()) keys.add(row.getPlaceKey());
        }
        return keys;
    }

    private void rememberDismissal(String userId, String placeId, String placeName) {
        if (userId == null || userId.isBlank()) return;
        String owner = userId.trim();
        if (placeId != null && !placeId.isBlank()) saveDismissal(owner, placeId.trim(), placeName);
        if (placeName != null && !placeName.isBlank()) saveDismissal(owner, placeName.trim().toLowerCase(Locale.ROOT), placeName);
    }

    private void saveDismissal(String userId, String placeKey, String placeName) {
        if (dismissedPlaceRepository.existsByUserIdAndPlaceKey(userId, placeKey)) return;
        DismissedPlace row = new DismissedPlace();
        row.setId(UUID.randomUUID().toString());
        row.setUserId(userId);
        row.setPlaceKey(placeKey);
        row.setPlaceName(placeName);
        row.setCreatedAt(Instant.now());
        dismissedPlaceRepository.save(row);
    }
}
