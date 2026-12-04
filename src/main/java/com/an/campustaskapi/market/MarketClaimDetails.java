package com.an.campustaskapi.market;

import java.time.LocalDateTime;

/** 仅领取者本人或发布者可以读取的领取详情。 */
public record MarketClaimDetails(Long id, Long postingId, Long claimantId, ClaimStatus status,
                                 LocalDateTime claimedAt, String submissionText, LocalDateTime submittedAt,
                                 String reviewNote, LocalDateTime reviewedAt) {
    static MarketClaimDetails from(MarketClaim claim) {
        return new MarketClaimDetails(claim.getId(), claim.getPosting().getId(), claim.getClaimant().getId(),
                claim.getStatus(), claim.getClaimedAt(), claim.getSubmissionText(), claim.getSubmittedAt(),
                claim.getReviewNote(), claim.getReviewedAt());
    }
}
