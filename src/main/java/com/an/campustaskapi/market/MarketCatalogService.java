package com.an.campustaskapi.market;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
@Transactional(readOnly = true)
public class MarketCatalogService {
    private final MarketPostingRepository postings;

    public MarketCatalogService(MarketPostingRepository postings) {
        this.postings = postings;
    }

    public MarketPage<MarketPostingResponse> list(int page, int size) {
        // 只浏览尚未截止且有剩余名额的校园公开任务；旧私人 tasks 不参与查询。
        var pageable = MarketPage.request(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        return MarketPage.from(postings.findByStatusAndDeadlineAfterAndRemainingSlotsGreaterThan(
                PostingStatus.OPEN, LocalDateTime.now(), 0, pageable).map(MarketPostingResponse::from));
    }

    public MarketPostingResponse detail(Long id) {
        return MarketPostingResponse.from(postings.findById(id).orElseThrow(() ->
                new MarketClaimException(HttpStatus.NOT_FOUND, "校园任务不存在")));
    }
}
