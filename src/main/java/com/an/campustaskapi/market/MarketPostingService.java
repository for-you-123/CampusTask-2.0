package com.an.campustaskapi.market;

import com.an.campustaskapi.task.InvalidTokenException;
import com.an.campustaskapi.task.User;
import com.an.campustaskapi.task.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class MarketPostingService {
    private final MarketPostingRepository repository;
    private final UserRepository userRepository;

    public MarketPostingService(MarketPostingRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional
    public MarketPostingResponse publish(CreatePostingRequest request, Long publisherId) {
        // Service 也检查必要业务条件，避免非 HTTP 调用绕过校验。
        LocalDateTime now = LocalDateTime.now();
        if (publisherId == null) {
            throw new InvalidTokenException();
        }
        if (request == null || request.title() == null || request.title().isBlank()
                || request.title().length() > 100) {
            throw new IllegalArgumentException("标题不能为空且不能超过100字符");
        }
        if (request.description() != null && request.description().length() > 255) {
            throw new IllegalArgumentException("描述不能超过255字符");
        }
        if (request.totalSlots() == null || request.totalSlots() < 1 || request.totalSlots() > 100) {
            throw new IllegalArgumentException("名额必须在1到100之间");
        }
        if (request.deadline() == null || !request.deadline().isAfter(now)) {
            throw new IllegalArgumentException("截止时间必须晚于当前时间");
        }

        // 发布者来自认证身份；不信任客户端自行指定的用户编号。
        User publisher = userRepository.findById(publisherId)
                .orElseThrow(InvalidTokenException::new);
        MarketPosting posting = new MarketPosting(publisher, request.title().strip(),
                request.description(), request.totalSlots(), request.deadline(), now);
        return MarketPostingResponse.from(repository.save(posting));
    }
}
