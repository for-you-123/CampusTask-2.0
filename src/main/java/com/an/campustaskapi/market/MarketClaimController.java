package com.an.campustaskapi.market;

import com.an.campustaskapi.task.AuthenticatedUser;
import com.an.campustaskapi.task.InvalidTokenException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/market/tasks/{postingId}/claims")
public class MarketClaimController {
    private final MarketClaimService service;

    public MarketClaimController(MarketClaimService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MarketClaimResponse claim(@PathVariable("postingId") Long postingId,
                                     @AuthenticationPrincipal AuthenticatedUser currentUser) {
        if (currentUser == null) throw new InvalidTokenException();
        return service.claim(postingId, currentUser.id());
    }

    @ExceptionHandler(MarketClaimException.class)
    public ResponseEntity<Map<String, Object>> handleClaimError(MarketClaimException ex) {
        return MarketErrors.response(ex);
    }
}
