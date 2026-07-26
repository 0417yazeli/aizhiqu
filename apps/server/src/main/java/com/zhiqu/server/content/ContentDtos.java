package com.zhiqu.server.content;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public final class ContentDtos {
    private ContentDtos() {}

    public record CategoryResponse(String id, String slug, String name) {}

    public record ContentSummary(
            String id,
            String type,
            String title,
            String summary,
            String coverUrl,
            String categoryName,
            String difficulty,
            int durationMinutes,
            boolean favorite
    ) {}

    public record ContentDetail(
            String id,
            String type,
            String title,
            String summary,
            String coverUrl,
            String categoryName,
            String difficulty,
            int durationMinutes,
            boolean favorite,
            String body,
            String mediaUrl,
            String sourceName,
            int ageMin,
            int ageMax
    ) {}

    public record HistoryUpdateRequest(
            @Min(value = 0, message = "学习进度不能小于0") int progressSeconds,
            @NotNull(message = "缺少完成状态") Boolean completed
    ) {}

    public record HistoryItem(
            ContentSummary content,
            int progressSeconds,
            boolean completed,
            Instant lastViewedAt
    ) {}
}
