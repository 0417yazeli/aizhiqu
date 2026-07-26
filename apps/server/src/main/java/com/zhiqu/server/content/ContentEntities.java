package com.zhiqu.server.content;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "categories")
class CategoryEntity {
    @Id @Column(length = 36) private String id;
    @Column(nullable = false, unique = true, length = 40) private String slug;
    @Column(nullable = false, length = 40) private String name;
    @Column(name = "sort_order", nullable = false) private int sortOrder;
    @Column(nullable = false) private boolean active;

    protected CategoryEntity() {}
    String getId() { return id; }
    String getSlug() { return slug; }
    String getName() { return name; }
    int getSortOrder() { return sortOrder; }
}

@Entity
@Table(name = "contents")
class ContentEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "category_id", nullable = false, length = 36) private String categoryId;
    @Column(nullable = false, length = 20) private String type;
    @Column(nullable = false, length = 120) private String title;
    @Column(nullable = false, length = 500) private String summary;
    @Column(columnDefinition = "TEXT") private String body;
    @Column(name = "cover_url", length = 500) private String coverUrl;
    @Column(name = "media_url", length = 500) private String mediaUrl;
    @Column(name = "source_name", nullable = false, length = 100) private String sourceName;
    @Column(name = "age_min", nullable = false) private int ageMin;
    @Column(name = "age_max", nullable = false) private int ageMax;
    @Column(nullable = false, length = 20) private String difficulty;
    @Column(name = "duration_minutes", nullable = false) private int durationMinutes;
    @Column(name = "featured_weight", nullable = false) private int featuredWeight;
    @Column(name = "view_count", nullable = false) private long viewCount;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected ContentEntity() {}
    String getId() { return id; }
    String getCategoryId() { return categoryId; }
    String getType() { return type; }
    String getTitle() { return title; }
    String getSummary() { return summary; }
    String getBody() { return body == null ? "" : body; }
    String getCoverUrl() { return coverUrl; }
    String getMediaUrl() { return mediaUrl; }
    String getSourceName() { return sourceName; }
    int getAgeMin() { return ageMin; }
    int getAgeMax() { return ageMax; }
    String getDifficulty() { return difficulty; }
    int getDurationMinutes() { return durationMinutes; }
    int getFeaturedWeight() { return featuredWeight; }
    long getViewCount() { return viewCount; }
    Instant getCreatedAt() { return createdAt; }
    String getStatus() { return status; }
    void recordView() { viewCount += 1; updatedAt = Instant.now(); }
}

@Entity
@Table(name = "favorites")
class FavoriteEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "user_id", nullable = false, length = 36) private String userId;
    @Column(name = "content_id", nullable = false, length = 36) private String contentId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;

    protected FavoriteEntity() {}
    FavoriteEntity(String userId, String contentId) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.contentId = contentId;
        this.createdAt = Instant.now();
    }
    String getContentId() { return contentId; }
}

@Entity
@Table(name = "viewing_history")
class ViewingHistoryEntity {
    @Id @Column(length = 36) private String id;
    @Column(name = "user_id", nullable = false, length = 36) private String userId;
    @Column(name = "content_id", nullable = false, length = 36) private String contentId;
    @Column(name = "progress_seconds", nullable = false) private int progressSeconds;
    @Column(nullable = false) private boolean completed;
    @Column(name = "last_viewed_at", nullable = false) private Instant lastViewedAt;

    protected ViewingHistoryEntity() {}
    ViewingHistoryEntity(String userId, String contentId, int progressSeconds, boolean completed) {
        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.contentId = contentId;
        update(progressSeconds, completed);
    }
    void update(int progressSeconds, boolean completed) {
        this.progressSeconds = Math.max(this.progressSeconds, progressSeconds);
        this.completed = this.completed || completed;
        this.lastViewedAt = Instant.now();
    }
    String getContentId() { return contentId; }
    int getProgressSeconds() { return progressSeconds; }
    boolean isCompleted() { return completed; }
    Instant getLastViewedAt() { return lastViewedAt; }
}
