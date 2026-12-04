package com.an.campustaskapi.market;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.util.List;

/** 稳定的分页接口结构，不直接暴露 Spring Data Page 的内部 JSON 结构。 */
public record MarketPage<T>(List<T> items, int page, int size, long totalElements, int totalPages) {
    static <T> MarketPage<T> from(Page<T> data) {
        return new MarketPage<>(data.getContent(), data.getNumber(), data.getSize(),
                data.getTotalElements(), data.getTotalPages());
    }

    static PageRequest request(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("page 必须非负，size 必须在1到100之间");
        }
        return PageRequest.of(page, size, sort);
    }
}
