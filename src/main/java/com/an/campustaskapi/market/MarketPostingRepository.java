package com.an.campustaskapi.market;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.Optional;

public interface MarketPostingRepository extends JpaRepository<MarketPosting, Long> {
    Page<MarketPosting> findByStatusAndDeadlineAfterAndRemainingSlotsGreaterThan(
            PostingStatus status, LocalDateTime now, int minimum, Pageable pageable);

    // 所有领取状态变更均先锁任务，再锁领取记录，保持一致的加锁顺序。
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from MarketPosting p where p.id = :id")
    Optional<MarketPosting> findLockedById(@Param("id") Long id);

    // 原子条件更新：只有可领取且仍有名额的任务才会被扣减。
    @Modifying
    @Query(value = """
            UPDATE task_postings SET remaining_slots = remaining_slots - 1
            WHERE id = :postingId AND publisher_id <> :claimantId
              AND status = 'OPEN' AND deadline > :attemptTime AND remaining_slots > 0
            """, nativeQuery = true)
    int reserveSlot(@Param("postingId") Long postingId,
                    @Param("claimantId") Long claimantId,
                    @Param("attemptTime") LocalDateTime attemptTime);
}
