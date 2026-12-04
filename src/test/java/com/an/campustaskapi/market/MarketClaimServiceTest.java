package com.an.campustaskapi.market;

import com.an.campustaskapi.task.InvalidTokenException;
import com.an.campustaskapi.task.User;
import com.an.campustaskapi.task.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketClaimServiceTest {
    @Mock MarketPostingRepository postings;
    @Mock MarketClaimRepository claims;
    @Mock UserRepository users;
    @InjectMocks MarketClaimService service;

    private void fixture(long publisherId) {
        User claimant = new User(5L, "claimant", "unused_hash");
        User publisher = new User(publisherId, "publisher", "unused_hash");
        MarketPosting posting = new MarketPosting(publisher, "Lab", null, 2,
                LocalDateTime.now().plusDays(1), LocalDateTime.now());
        ReflectionTestUtils.setField(posting, "id", 9L);
        when(users.findById(5L)).thenReturn(Optional.of(claimant));
        when(postings.findById(9L)).thenReturn(Optional.of(posting));
    }

    @Test void claimsWithAuthenticatedUser() {
        fixture(1L);
        when(postings.reserveSlot(eq(9L), eq(5L), any(LocalDateTime.class))).thenReturn(1);
        when(claims.saveAndFlush(any(MarketClaim.class))).thenAnswer(inv -> {
            MarketClaim claim = inv.getArgument(0);
            ReflectionTestUtils.setField(claim, "id", 11L);
            return claim;
        });
        MarketClaimResponse result = service.claim(9L, 5L);
        assertEquals(11L, result.id());
        assertEquals(9L, result.postingId());
        assertEquals(5L, result.claimantId());
        assertEquals(ClaimStatus.CLAIMED, result.status());
        var order = inOrder(postings, claims);
        order.verify(postings).reserveSlot(eq(9L), eq(5L), any(LocalDateTime.class));
        order.verify(claims).saveAndFlush(any(MarketClaim.class));
    }

    @Test void rejectsUnknownUser() {
        when(users.findById(5L)).thenReturn(Optional.empty());
        assertThrows(InvalidTokenException.class, () -> service.claim(9L, 5L));
        verifyNoInteractions(postings, claims);
    }

    @Test void rejectsMissingPosting() {
        when(users.findById(5L)).thenReturn(Optional.of(new User(5L, "student", "hash")));
        when(postings.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(MarketClaimException.class,
                () -> service.claim(9L, 5L)).getStatus());
        verifyNoInteractions(claims);
    }

    @Test void rejectsOwnPosting() {
        fixture(5L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(MarketClaimException.class,
                () -> service.claim(9L, 5L)).getStatus());
        verify(postings, never()).reserveSlot(anyLong(), anyLong(), any());
        verifyNoInteractions(claims);
    }

    @Test void rejectsDuplicateBeforeReservation() {
        fixture(1L);
        when(claims.existsByPosting_IdAndClaimant_Id(9L, 5L)).thenReturn(true);
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.claim(9L, 5L)).getStatus());
        verify(postings, never()).reserveSlot(anyLong(), anyLong(), any());
        verify(claims, never()).saveAndFlush(any());
    }

    @Test void rejectsWhenAtomicUpdateChangesNoRows() {
        fixture(1L);
        when(postings.reserveSlot(eq(9L), eq(5L), any(LocalDateTime.class))).thenReturn(0);
        assertEquals(HttpStatus.CONFLICT, assertThrows(MarketClaimException.class,
                () -> service.claim(9L, 5L)).getStatus());
        verify(claims, never()).saveAndFlush(any());
    }

    @Test void propagatesConstraintConflictAsRuntimeException() {
        fixture(1L);
        when(postings.reserveSlot(eq(9L), eq(5L), any(LocalDateTime.class))).thenReturn(1);
        when(claims.saveAndFlush(any(MarketClaim.class)))
                .thenThrow(new DataIntegrityViolationException("unique conflict"));
        MarketClaimException ex = assertThrows(MarketClaimException.class, () -> service.claim(9L, 5L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertInstanceOf(DataIntegrityViolationException.class, ex.getCause());
        // Mockito 测试只能验证异常传播；真实事务回滚由 MySQL IT 验证。
    }
}
