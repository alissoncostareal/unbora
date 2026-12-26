package com.unbora.api.activity;

import java.time.Instant;

public record ImageEnrichmentEvent(
        String venue,
        String city,
        String visualQuery,
        String categoryTag,
        Instant timestamp
) {}
