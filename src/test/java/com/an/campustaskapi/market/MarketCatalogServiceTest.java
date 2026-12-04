package com.an.campustaskapi.market;

import com.an.campustaskapi.task.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketCatalogServiceTest {
    @Mock MarketPostingRepository postings;
    @InjectMocks MarketCatalogService service;

    @Test void queriesOpenUnexpiredPostingsWithSlotsAndStableSort() {
        var pageable = PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        MarketPosting posting = new MarketPosting(new User(1L, "publisher", "unused"), "Lab", null,
                1, LocalDateTime.now().plusDays(1), LocalDateTime.now());
        when(postings.findByStatusAndDeadlineAfterAndRemainingSlotsGreaterThan(
                eq(PostingStatus.OPEN), any(LocalDateTime.class), eq(0), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(posting), pageable, 1));
        MarketPage<MarketPostingResponse> result = service.list(0, 20);
        assertEquals(1, result.totalElements());
        assertEquals("Lab", result.items().get(0).title());
    }

    @Test void invalidPageSizeRejectedBeforeQuery() {
        assertThrows(IllegalArgumentException.class, () -> service.list(0, 101));
        verifyNoInteractions(postings);
    }

    @Test void missingPostingReturns404() {
        when(postings.findById(9L)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(MarketClaimException.class,
                () -> service.detail(9L)).getStatus());
    }
}
