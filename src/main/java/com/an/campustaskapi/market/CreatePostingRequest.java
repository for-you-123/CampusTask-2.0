package com.an.campustaskapi.market;

import jakarta.validation.constraints.*;

import java.time.LocalDateTime;

/** 发布者身份不允许由请求体指定。 */
public record CreatePostingRequest(
        @NotBlank(message = "标题不能为空")
        @Size(max = 100, message = "标题不能超过100字符")
        String title,
        @Size(max = 255, message = "描述不能超过255字符")
        String description,
        @NotNull(message = "名额不能为空")
        @Min(value = 1, message = "名额至少为1")
        @Max(value = 100, message = "名额最多为100")
        Integer totalSlots,
        @NotNull(message = "截止时间不能为空")
        @Future(message = "截止时间必须晚于当前时间")
        LocalDateTime deadline
) {}
