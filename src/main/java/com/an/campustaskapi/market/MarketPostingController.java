package com.an.campustaskapi.market;

import com.an.campustaskapi.task.AuthenticatedUser;
import com.an.campustaskapi.task.InvalidTokenException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/market/tasks")
public class MarketPostingController {
    private final MarketPostingService service;

    public MarketPostingController(MarketPostingService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MarketPostingResponse publish(@Valid @RequestBody CreatePostingRequest request,
                                         @AuthenticationPrincipal AuthenticatedUser currentUser) {
        if (currentUser == null) {
            throw new InvalidTokenException();
        }
        return service.publish(request, currentUser.id());
    }
}
