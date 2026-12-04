package com.an.campustaskapi.market;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewClaimRequest(
        @NotNull(message = "审核结果不能为空") Boolean approved,
        @Size(max = 500, message = "审核意见不能超过500字符") String note) {}
