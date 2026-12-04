package com.an.campustaskapi.market;

import com.an.campustaskapi.task.AuthenticatedUser;
import com.an.campustaskapi.task.InvalidTokenException;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/market/tasks/{postingId}/claims")
public class MarketWorkflowController {
    private final MarketWorkflowService service;

    public MarketWorkflowController(MarketWorkflowService service) { this.service = service; }

    @GetMapping("/mine")
    public MarketClaimDetails mine(@PathVariable("postingId") Long postingId,
                                   @AuthenticationPrincipal AuthenticatedUser user) {
        return service.mine(postingId, id(user));
    }

    @GetMapping
    public MarketPage<MarketClaimDetails> list(@PathVariable("postingId") Long postingId,
                                              @RequestParam(name = "page", defaultValue = "0") int page,
                                              @RequestParam(name = "size", defaultValue = "20") int size,
                                              @AuthenticationPrincipal AuthenticatedUser user) {
        return service.list(postingId, id(user), page, size);
    }

    @PostMapping("/{claimId}/cancel")
    public MarketClaimDetails cancel(@PathVariable("postingId") Long postingId,
                                     @PathVariable("claimId") Long claimId,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return service.cancel(postingId, claimId, id(user));
    }

    @PostMapping("/{claimId}/submit")
    public MarketClaimDetails submit(@PathVariable("postingId") Long postingId,
                                     @PathVariable("claimId") Long claimId,
                                     @AuthenticationPrincipal AuthenticatedUser user,
                                     @Valid @RequestBody SubmitClaimRequest request) {
        return service.submit(postingId, claimId, id(user), request);
    }

    @PostMapping("/{claimId}/review")
    public MarketClaimDetails review(@PathVariable("postingId") Long postingId,
                                     @PathVariable("claimId") Long claimId,
                                     @AuthenticationPrincipal AuthenticatedUser user,
                                     @Valid @RequestBody ReviewClaimRequest request) {
        return service.review(postingId, claimId, id(user), request);
    }

    private static Long id(AuthenticatedUser user) {
        if (user == null) throw new InvalidTokenException();
        return user.id();
    }

    @ExceptionHandler(MarketClaimException.class)
    public ResponseEntity<Map<String, Object>> error(MarketClaimException ex) {
        return MarketErrors.response(ex);
    }
}
