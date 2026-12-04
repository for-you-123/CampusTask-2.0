package com.an.campustaskapi.market;

import com.an.campustaskapi.task.InvalidTokenException;
import com.an.campustaskapi.task.User;
import com.an.campustaskapi.task.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketPostingServiceTest {
    @Mock
    private MarketPostingRepository repository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private MarketPostingService service;

    private CreatePostingRequest request(String title, Integer slots, LocalDateTime deadline) {
        return new CreatePostingRequest(title, "Move equipment", slots, deadline);
    }

    @Test
    void publishesWithAuthenticatedOwnerAndInitialSlots() {
        User user = new User(5L, "student", "unused_hash");
        LocalDateTime deadline = LocalDateTime.now().plusDays(2);
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(repository.save(any(MarketPosting.class))).thenAnswer(invocation -> {
            MarketPosting posting = invocation.getArgument(0);
            ReflectionTestUtils.setField(posting, "id", 9L);
            assertSame(user, posting.getPublisher());
            return posting;
        });

        MarketPostingResponse result = service.publish(request("  Lab task  ", 3, deadline), 5L);

        assertEquals(9L, result.id());
        assertEquals(5L, result.publisherId());
        assertEquals("Lab task", result.title());
        assertEquals(3, result.totalSlots());
        assertEquals(3, result.remainingSlots());
        assertEquals(PostingStatus.OPEN, result.status());
        assertEquals(deadline, result.deadline());
        assertNotNull(result.createdAt());
        verify(repository).save(any(MarketPosting.class));
    }

    @Test
    void rejectsPastDeadline() {
        assertThrows(IllegalArgumentException.class,
                () -> service.publish(request("Task", 1, LocalDateTime.now().minusDays(1)), 5L));
        verifyNoInteractions(repository, userRepository);
    }

    @Test
    void rejectsInvalidSlotCounts() {
        LocalDateTime deadline = LocalDateTime.now().plusDays(2);
        assertThrows(IllegalArgumentException.class,
                () -> service.publish(request("Task", 0, deadline), 5L));
        assertThrows(IllegalArgumentException.class,
                () -> service.publish(request("Task", 101, deadline), 5L));
        assertThrows(IllegalArgumentException.class,
                () -> service.publish(request("Task", null, deadline), 5L));
        verifyNoInteractions(repository, userRepository);
    }

    @Test
    void rejectsUnknownPublisherWithoutSaving() {
        when(userRepository.findById(5L)).thenReturn(Optional.empty());
        assertThrows(InvalidTokenException.class,
                () -> service.publish(request("Task", 1, LocalDateTime.now().plusDays(2)), 5L));
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsBlankTitle() {
        assertThrows(IllegalArgumentException.class,
                () -> service.publish(request("   ", 1, LocalDateTime.now().plusDays(2)), 5L));
        verifyNoInteractions(repository, userRepository);
    }
}
