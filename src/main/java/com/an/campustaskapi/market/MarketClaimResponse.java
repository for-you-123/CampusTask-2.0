package com.an.campustaskapi.market;

import java.time.LocalDateTime;

public record MarketClaimResponse(Long id, Long postingId, Long claimantId,
                                  ClaimStatus status, LocalDateTime claimedAt) {
    static MarketClaimResponse from(MarketClaim claim) {
        return new MarketClaimResponse(claim.getId(), claim.getPosting().getId(),
                claim.getClaimant().getId(), claim.getStatus(), claim.getClaimedAt());
    }
}
