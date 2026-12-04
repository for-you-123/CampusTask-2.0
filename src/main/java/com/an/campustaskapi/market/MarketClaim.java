package com.an.campustaskapi.market;

import com.an.campustaskapi.task.User;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

@Entity
@Table(name = "task_claims", uniqueConstraints = @UniqueConstraint(
        name = "uk_claim_posting_user", columnNames = {"posting_id", "claimant_id"}))
public class MarketClaim {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "posting_id", nullable = false)
    private MarketPosting posting;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claimant_id", nullable = false)
    private User claimant;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR) // Keep the schema extensible across MySQL versions.
    @Column(nullable = false, length = 20)
    private ClaimStatus status;
    @Column(name = "claimed_at", nullable = false)
    private LocalDateTime claimedAt;

    // 保留最新一次提交与审核结果，不保存完整修订历史。
    @Column(name = "submission_text", length = 2000)
    private String submissionText;
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
    @Column(name = "review_note", length = 500)
    private String reviewNote;

    protected MarketClaim() {}

    MarketClaim(MarketPosting posting, User claimant, LocalDateTime claimedAt) {
        this.posting = posting;
        this.claimant = claimant;
        this.claimedAt = claimedAt;
        this.status = ClaimStatus.CLAIMED;
    }

    // 状态迁移必须经过持有数据库行锁的业务服务。
    void cancel() { this.status = ClaimStatus.CANCELLED; }

    void submit(String text, LocalDateTime now) {
        this.submissionText = text;
        this.submittedAt = now;
        this.reviewNote = null;
        this.reviewedAt = null;
        this.status = ClaimStatus.SUBMITTED;
    }

    void review(boolean approved, String note, LocalDateTime now) {
        this.status = approved ? ClaimStatus.APPROVED : ClaimStatus.REJECTED;
        this.reviewNote = note;
        this.reviewedAt = now;
    }

    public String getSubmissionText() { return submissionText; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }
    public String getReviewNote() { return reviewNote; }

    public Long getId() { return id; }
    public MarketPosting getPosting() { return posting; }
    public User getClaimant() { return claimant; }
    public ClaimStatus getStatus() { return status; }
    public LocalDateTime getClaimedAt() { return claimedAt; }
}
