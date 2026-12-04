package com.an.campustaskapi.market;

import com.an.campustaskapi.task.User;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "task_postings", indexes = @Index(
        name = "idx_posting_status_created", columnList = "status,created_at,id"))
public class MarketPosting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "publisher_id", nullable = false)
    private User publisher;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 255)
    private String description;

    @Column(name = "total_slots", nullable = false)
    private int totalSlots;

    @Column(name = "remaining_slots", nullable = false)
    private int remainingSlots;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PostingStatus status;

    @Column(nullable = false)
    private LocalDateTime deadline;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected MarketPosting() {
        // JPA 需要无参构造器。
    }

    MarketPosting(User publisher, String title, String description,
                  int totalSlots, LocalDateTime deadline, LocalDateTime createdAt) {
        this.publisher = publisher;
        this.title = title;
        this.description = description;
        this.totalSlots = totalSlots;
        this.remainingSlots = totalSlots;
        this.status = PostingStatus.OPEN;
        this.deadline = deadline;
        this.createdAt = createdAt;
    }

    /** 调用者必须先获得此任务的数据库写锁。 */
    void releaseSlot() {
        if (remainingSlots >= totalSlots) {
            throw new IllegalStateException("任务名额数据不一致");
        }
        remainingSlots++;
    }

    public Long getId() { return id; }
    public User getPublisher() { return publisher; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public int getTotalSlots() { return totalSlots; }
    public int getRemainingSlots() { return remainingSlots; }
    public PostingStatus getStatus() { return status; }
    public LocalDateTime getDeadline() { return deadline; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
