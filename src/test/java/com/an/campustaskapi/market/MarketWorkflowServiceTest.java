package com.an.campustaskapi.market;

import com.an.campustaskapi.task.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketWorkflowServiceTest {
    @Mock MarketPostingRepository postings;
    @Mock MarketClaimRepository claims;
    @InjectMocks MarketWorkflowService service;
    private MarketPosting posting;
    private MarketClaim claim;

    @BeforeEach void setup() {
        posting = new MarketPosting(new User(1L, "publisher", "unused"), "Lab", null,
                2, LocalDateTime.now().plusDays(1), LocalDateTime.now());
        ReflectionTestUtils.setField(posting, "id", 9L);
        ReflectionTestUtils.setField(posting, "remainingSlots", 1);
        claim = new MarketClaim(posting, new User(5L, "claimant", "unused"), LocalDateTime.now());
        ReflectionTestUtils.setField(claim, "id", 11L);
    }

    private void lockBoth() {
        when(postings.findLockedById(9L)).thenReturn(Optional.of(posting));
        when(claims.findLocked(11L, 9L)).thenReturn(Optional.of(claim));
    }

    @Test void cancellationReleasesOneSlotAndCannotRepeat() {
        lockBoth();
        assertEquals(ClaimStatus.CANCELLED, service.cancel(9L, 11L, 5L).status());
        assertEquals(2, posting.getRemainingSlots());
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.cancel(9L, 11L, 5L)).getStatus());
        assertEquals(2, posting.getRemainingSlots());
        var order = inOrder(postings, claims);
        order.verify(postings).findLockedById(9L);
        order.verify(claims).findLocked(11L, 9L);
    }

    @Test void strangerCannotCancel() {
        lockBoth();
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(MarketClaimException.class,
                () -> service.cancel(9L, 11L, 6L)).getStatus());
        assertEquals(1, posting.getRemainingSlots());
        assertEquals(ClaimStatus.CLAIMED, claim.getStatus());
    }

    @Test void claimantSubmitsAndPublisherApproves() {
        lockBoth();
        assertEquals(ClaimStatus.SUBMITTED, service.submit(9L, 11L, 5L,
                new SubmitClaimRequest("done")).status());
        MarketClaimDetails result = service.review(9L, 11L, 1L, new ReviewClaimRequest(true, "ok"));
        assertEquals(ClaimStatus.APPROVED, result.status());
        assertEquals("done", result.submissionText());
        assertEquals("ok", result.reviewNote());
        assertNotNull(result.reviewedAt());
        assertEquals(1, posting.getRemainingSlots());
    }

    @Test void rejectionAllowsResubmissionAndClearsPreviousReview() {
        lockBoth();
        service.submit(9L, 11L, 5L, new SubmitClaimRequest("first"));
        assertEquals(ClaimStatus.REJECTED, service.review(9L, 11L, 1L,
                new ReviewClaimRequest(false, "revise")).status());
        MarketClaimDetails result = service.submit(9L, 11L, 5L, new SubmitClaimRequest("second"));
        assertEquals(ClaimStatus.SUBMITTED, result.status());
        assertEquals("second", result.submissionText());
        assertNull(result.reviewNote());
        assertNull(result.reviewedAt());
    }

    @Test void strangerCannotReview() {
        when(postings.findLockedById(9L)).thenReturn(Optional.of(posting));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(MarketClaimException.class,
                () -> service.review(9L, 11L, 5L, new ReviewClaimRequest(true, null))).getStatus());
        verifyNoInteractions(claims);
    }

    @Test void cannotReviewBeforeSubmission() {
        lockBoth();
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.review(9L, 11L, 1L, new ReviewClaimRequest(true, null))).getStatus());
    }

    @Test void expiredPostingRejectsSubmission() {
        lockBoth();
        ReflectionTestUtils.setField(posting, "deadline", LocalDateTime.now().minusDays(1));
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.submit(9L, 11L, 5L, new SubmitClaimRequest("late"))).getStatus());
        assertEquals(ClaimStatus.CLAIMED, claim.getStatus());
    }

    @Test void cannotCancelSubmittedClaim() {
        lockBoth();
        service.submit(9L, 11L, 5L, new SubmitClaimRequest("done"));
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.cancel(9L, 11L, 5L)).getStatus());
        assertEquals(1, posting.getRemainingSlots());
    }

    @Test void claimFromAnotherPostingCannotBeModified() {
        when(postings.findLockedById(9L)).thenReturn(Optional.of(posting));
        when(claims.findLocked(12L, 9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(MarketClaimException.class,
                () -> service.cancel(9L, 12L, 5L)).getStatus());
    }

    @Test void listingIsRestrictedToPublisher() {
        when(postings.findById(9L)).thenReturn(Optional.of(posting));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(MarketClaimException.class,
                () -> service.list(9L, 5L, 0, 20)).getStatus());
        verifyNoInteractions(claims);
    }
}
