package com.an.campustaskapi.market;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmitClaimRequest(
        @NotBlank(message = "提交内容不能为空")
        @Size(max = 2000, message = "提交内容不能超过2000字符") String content) {}
