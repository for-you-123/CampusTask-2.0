package com.an.campustaskapi.market;

import com.an.campustaskapi.task.InvalidTokenException;
import com.an.campustaskapi.task.User;
import com.an.campustaskapi.task.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
public class MarketClaimService {
    private final MarketPostingRepository postings;
    private final MarketClaimRepository claims;
    private final UserRepository users;

    public MarketClaimService(MarketPostingRepository postings, MarketClaimRepository claims,
                              UserRepository users) {
        this.postings = postings;
        this.claims = claims;
        this.users = users;
    }

    @Transactional
    public MarketClaimResponse claim(Long postingId, Long claimantId) {
        if (claimantId == null) throw new InvalidTokenException();
        if (postingId == null || postingId <= 0) throw new IllegalArgumentException("任务编号不合法");
        User claimant = users.findById(claimantId).orElseThrow(InvalidTokenException::new);
        MarketPosting posting = postings.findById(postingId).orElseThrow(() ->
                new MarketClaimException(HttpStatus.NOT_FOUND, "校园任务不存在"));
        if (Objects.equals(posting.getPublisher().getId(), claimantId)) {
            throw new MarketClaimException(HttpStatus.FORBIDDEN, "不能领取自己发布的任务");
        }
        // 此查询只用于提前拒绝重复请求；并发下由数据库唯一约束兜底。
        if (claims.existsByPosting_IdAndClaimant_Id(postingId, claimantId)) {
            throw new MarketClaimException(HttpStatus.CONFLICT, "已经领取过该任务");
        }
        LocalDateTime now = LocalDateTime.now();
        // SQL 同时检查状态、名额、截止时间和发布者，不能靠 Java 先查后减保证安全。
        if (postings.reserveSlot(postingId, claimantId, now) != 1) {
            throw new MarketClaimException(HttpStatus.CONFLICT, "任务已截止、已满或不可领取");
        }
        try {
            // 强制在事务中执行插入，数据库唯一约束负责防止并发重复领取。
            // 批量 SQL 不同步已加载的 posting 字段；此处只使用其 ID，不再读取名额或保存它。
            return MarketClaimResponse.from(claims.saveAndFlush(new MarketClaim(posting, claimant, now)));
        } catch (DataIntegrityViolationException ex) {
            // 运行时异常退出事务，已扣减的名额随事务回滚。
            throw new MarketClaimException(HttpStatus.CONFLICT, "领取记录发生冲突，操作已回滚", ex);
        }
    }
}
