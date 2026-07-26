package com.zhiqu.server.content;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.zhiqu.server.content.ContentDtos.CategoryResponse;
import static com.zhiqu.server.content.ContentDtos.ContentDetail;
import static com.zhiqu.server.content.ContentDtos.ContentSummary;
import static com.zhiqu.server.content.ContentDtos.HistoryItem;
import static com.zhiqu.server.content.ContentDtos.HistoryUpdateRequest;

@RestController
public class ContentController {
    private final ContentService contentService;

    public ContentController(ContentService contentService) {
        this.contentService = contentService;
    }

    @GetMapping("/api/categories")
    List<CategoryResponse> categories() {
        return contentService.listCategories();
    }

    @GetMapping("/api/contents")
    List<ContentSummary> contents(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "recommended") String sort,
            Authentication authentication
    ) {
        return contentService.list(type, category, sort, userId(authentication));
    }

    @GetMapping("/api/contents/{contentId}")
    ContentDetail content(@PathVariable String contentId, Authentication authentication) {
        return contentService.get(contentId, userId(authentication));
    }

    @GetMapping("/api/favorites")
    List<ContentSummary> favorites(Authentication authentication) {
        return contentService.listFavorites(authentication.getName());
    }

    @PutMapping("/api/favorites/{contentId}")
    ResponseEntity<Void> addFavorite(@PathVariable String contentId, Authentication authentication) {
        contentService.addFavorite(authentication.getName(), contentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/favorites/{contentId}")
    ResponseEntity<Void> removeFavorite(@PathVariable String contentId, Authentication authentication) {
        contentService.removeFavorite(authentication.getName(), contentId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/history")
    List<HistoryItem> history(Authentication authentication) {
        return contentService.listHistory(authentication.getName());
    }

    @PutMapping("/api/history/{contentId}")
    ResponseEntity<Void> updateHistory(
            @PathVariable String contentId,
            @Valid @RequestBody HistoryUpdateRequest request,
            Authentication authentication
    ) {
        contentService.updateHistory(
                authentication.getName(), contentId, request.progressSeconds(), request.completed()
        );
        return ResponseEntity.noContent().build();
    }

    private String userId(Authentication authentication) {
        return authentication == null ? null : authentication.getName();
    }
}
