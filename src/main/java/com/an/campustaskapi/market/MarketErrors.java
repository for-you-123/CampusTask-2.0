package com.an.campustaskapi.market;

import org.springframework.http.ResponseEntity;
import java.time.LocalDateTime;
import java.util.Map;

final class MarketErrors {
    private MarketErrors() {}
    static ResponseEntity<Map<String, Object>> response(MarketClaimException ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of(
                "status", ex.getStatus().value(), "message", ex.getMessage(),
                "timestamp", LocalDateTime.now().toString()));
    }
}
