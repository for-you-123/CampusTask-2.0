package com.an.campustaskapi.market;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/market/tasks")
public class MarketCatalogController {
    private final MarketCatalogService service;

    public MarketCatalogController(MarketCatalogService service) { this.service = service; }

    @GetMapping
    public MarketPage<MarketPostingResponse> list(@RequestParam(name = "page", defaultValue = "0") int page,
                                                  @RequestParam(name = "size", defaultValue = "20") int size) {
        return service.list(page, size);
    }

    @GetMapping("/{postingId}")
    public MarketPostingResponse detail(@PathVariable("postingId") Long postingId) {
        return service.detail(postingId);
    }

    @ExceptionHandler(MarketClaimException.class)
    public ResponseEntity<Map<String, Object>> error(MarketClaimException ex) {
        return MarketErrors.response(ex);
    }
}
