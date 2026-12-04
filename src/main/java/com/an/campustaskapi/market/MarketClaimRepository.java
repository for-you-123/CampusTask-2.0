package com.an.campustaskapi.market;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import org.springframework.transaction.annotation.Transactional;

public interface MarketClaimRepository extends JpaRepository<MarketClaim, Long> {
    boolean existsByPosting_IdAndClaimant_Id(Long postingId, Long claimantId);
    long countByPosting_Id(Long postingId);
    Optional<MarketClaim> findByPosting_IdAndClaimant_Id(Long postingId, Long claimantId);
    Page<MarketClaim> findByPosting_Id(Long postingId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from MarketClaim c where c.id = :id and c.posting.id = :postingId")
    Optional<MarketClaim> findLocked(@Param("id") Long id, @Param("postingId") Long postingId);

    @Transactional
    void deleteByPosting_Id(Long postingId);
}
