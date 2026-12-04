package com.an.campustaskapi.market;

import java.time.LocalDateTime;

/** 只返回接口需要的字段，不直接序列化 User 实体。 */
public record MarketPostingResponse(
        Long id, Long publisherId, String title, String description,
        int totalSlots, int remainingSlots, PostingStatus status,
        LocalDateTime deadline, LocalDateTime createdAt
) {
    static MarketPostingResponse from(MarketPosting posting) {
        return new MarketPostingResponse(
                posting.getId(), posting.getPublisher().getId(),
                posting.getTitle(), posting.getDescription(),
                posting.getTotalSlots(), posting.getRemainingSlots(),
                posting.getStatus(), posting.getDeadline(), posting.getCreatedAt());
    }
}
