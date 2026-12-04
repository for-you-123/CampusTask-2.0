package com.an.campustaskapi.market;

import com.an.campustaskapi.task.InvalidTokenException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.Objects;

@Service
public class MarketWorkflowService {
    private final MarketPostingRepository postings;
    private final MarketClaimRepository claims;

    public MarketWorkflowService(MarketPostingRepository postings, MarketClaimRepository claims) {
        this.postings = postings;
        this.claims = claims;
    }

    @Transactional
    public MarketClaimDetails cancel(Long postingId, Long claimId, Long userId) {
        MarketPosting posting = lockPosting(postingId, userId);
        MarketClaim claim = lockClaim(postingId, claimId);
        requireClaimant(claim, userId);
        if (claim.getStatus() != ClaimStatus.CLAIMED && claim.getStatus() != ClaimStatus.REJECTED) {
            throw conflict("当前状态不能取消领取");
        }
        // 持有任务和领取记录的写锁，状态变更及名额释放由同一事务提交。
        posting.releaseSlot();
        claim.cancel();
        return MarketClaimDetails.from(claim);
    }

    @Transactional
    public MarketClaimDetails submit(Long postingId, Long claimId, Long userId, SubmitClaimRequest request) {
        MarketPosting posting = lockPosting(postingId, userId);
        MarketClaim claim = lockClaim(postingId, claimId);
        requireClaimant(claim, userId);
        if (request == null || request.content() == null || request.content().isBlank()
                || request.content().length() > 2000) {
            throw new IllegalArgumentException("提交内容必须为1到2000字符");
        }
        if (claim.getStatus() != ClaimStatus.CLAIMED && claim.getStatus() != ClaimStatus.REJECTED) {
            throw conflict("当前状态不能提交任务");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!posting.getDeadline().isAfter(now)) throw conflict("任务已截止");
        claim.submit(request.content().strip(), now);
        return MarketClaimDetails.from(claim);
    }

    @Transactional
    public MarketClaimDetails review(Long postingId, Long claimId, Long userId, ReviewClaimRequest request) {
        MarketPosting posting = lockPosting(postingId, userId);
        requirePublisher(posting, userId);
        MarketClaim claim = lockClaim(postingId, claimId);
        if (request == null || request.approved() == null || (request.note() != null && request.note().length() > 500)) {
            throw new IllegalArgumentException("审核结果必填，意见最多500字符");
        }
        if (claim.getStatus() != ClaimStatus.SUBMITTED) throw conflict("只有已提交的任务才能审核");
        // 审核允许在截止日期后进行；驳回后仅可在截止前重新提交。
        claim.review(request.approved(), request.note(), LocalDateTime.now());
        return MarketClaimDetails.from(claim);
    }

    @Transactional(readOnly = true)
    public MarketClaimDetails mine(Long postingId, Long userId) {
        requireIdentity(userId);
        return MarketClaimDetails.from(claims.findByPosting_IdAndClaimant_Id(postingId, userId)
                .orElseThrow(() -> new MarketClaimException(HttpStatus.NOT_FOUND, "领取记录不存在")));
    }

    @Transactional(readOnly = true)
    public MarketPage<MarketClaimDetails> list(Long postingId, Long userId, int page, int size) {
        requireIdentity(userId);
        MarketPosting posting = postings.findById(postingId).orElseThrow(MarketWorkflowService::missingPosting);
        requirePublisher(posting, userId);
        return MarketPage.from(claims.findByPosting_Id(postingId,
                MarketPage.request(page, size, Sort.by(Sort.Direction.DESC, "id"))).map(MarketClaimDetails::from));
    }

    private MarketPosting lockPosting(Long id, Long userId) {
        requireIdentity(userId);
        if (id == null || id <= 0) throw new IllegalArgumentException("任务编号不合法");
        return postings.findLockedById(id).orElseThrow(MarketWorkflowService::missingPosting);
    }

    private MarketClaim lockClaim(Long postingId, Long claimId) {
        if (claimId == null || claimId <= 0) throw new IllegalArgumentException("领取编号不合法");
        return claims.findLocked(claimId, postingId)
                .orElseThrow(() -> new MarketClaimException(HttpStatus.NOT_FOUND, "领取记录不存在"));
    }

    private static void requireIdentity(Long userId) {
        if (userId == null) throw new InvalidTokenException();
    }

    private static void requireClaimant(MarketClaim claim, Long id) {
        if (!Objects.equals(claim.getClaimant().getId(), id)) {
            throw new MarketClaimException(HttpStatus.FORBIDDEN, "仅领取者本人可以操作");
        }
    }

    private static void requirePublisher(MarketPosting posting, Long id) {
        if (!Objects.equals(posting.getPublisher().getId(), id)) {
            throw new MarketClaimException(HttpStatus.FORBIDDEN, "仅任务发布者可以操作");
        }
    }

    private static MarketClaimException conflict(String message) {
        return new MarketClaimException(HttpStatus.CONFLICT, message);
    }

    private static MarketClaimException missingPosting() {
        return new MarketClaimException(HttpStatus.NOT_FOUND, "校园任务不存在");
    }
}
