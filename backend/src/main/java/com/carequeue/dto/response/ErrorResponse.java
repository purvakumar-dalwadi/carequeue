package com.carequeue.dto.response;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized SRS §10.4 error response envelope.
 */
public record ErrorResponse(
        boolean success,
        Object data,
        ErrorDetail error,
        Instant timestamp
) {
    public record ErrorDetail(
            String code,
            String message,
            Map<String, Object> details
    ) {}

    public static ErrorResponse of(String code, String message, Map<String, ?> details, Instant timestamp) {
        Map<String, Object> safeDetails = details == null
                ? Map.of()
                : details.entrySet().stream()
                        .collect(java.util.stream.Collectors.toMap(
                                Map.Entry::getKey,
                                Map.Entry::getValue,
                                (a, b) -> b,
                                java.util.LinkedHashMap::new
                        ));
        return new ErrorResponse(false, null, new ErrorDetail(code, message, safeDetails), timestamp);
    }
}
