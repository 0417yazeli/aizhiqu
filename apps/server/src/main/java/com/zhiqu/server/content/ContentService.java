package com.zhiqu.server.content;

import com.zhiqu.server.common.ApiException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.zhiqu.server.content.ContentDtos.CategoryResponse;
import static com.zhiqu.server.content.ContentDtos.ContentDetail;
import static com.zhiqu.server.content.ContentDtos.ContentSummary;
import static com.zhiqu.server.content.ContentDtos.HistoryItem;

@Service
public class ContentService {
    private final CategoryRepository categories;
    private final ContentRepository contents;
    private final FavoriteRepository favorites;
    private final ViewingHistoryRepository history;

    public ContentService(
            CategoryRepository categories,
            ContentRepository contents,
            FavoriteRepository favorites,
            ViewingHistoryRepository history
    ) {
        this.categories = categories;
        this.contents = contents;
        this.favorites = favorites;
        this.history = history;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories() {
        return categories.findAllByActiveTrueOrderBySortOrderAsc().stream()
                .map(category -> new CategoryResponse(category.getId(), category.getSlug(), category.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ContentSummary> list(String type, String categorySlug, String sort, String userId) {
        Map<String, CategoryEntity> categoryMap = activeCategoriesById();
        Sort databaseSort = switch (sort == null ? "recommended" : sort) {
            case "popular" -> Sort.by(Sort.Direction.DESC, "viewCount");
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "featuredWeight");
        };
        String categoryId = categorySlug == null ? null : categories.findBySlugAndActiveTrue(categorySlug)
                .map(CategoryEntity::getId).orElse("missing");
        return contents.findAllByStatus("PUBLISHED", databaseSort).stream()
                .filter(content -> type == null || type.isBlank() || content.getType().equalsIgnoreCase(type))
                .filter(content -> categoryId == null || content.getCategoryId().equals(categoryId))
                .map(content -> toSummary(content, categoryMap, userId))
                .toList();
    }

    @Transactional
    public ContentDetail get(String contentId, String userId) {
        ContentEntity content = requirePublished(contentId);
        content.recordView();
        CategoryEntity category = categories.findById(content.getCategoryId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "内容分类不存在"));
        return new ContentDetail(
                content.getId(), content.getType(), content.getTitle(), content.getSummary(), content.getCoverUrl(),
                category.getName(), content.getDifficulty(), content.getDurationMinutes(), isFavorite(userId, contentId),
                content.getBody(), content.getMediaUrl(), content.getSourceName(), content.getAgeMin(), content.getAgeMax()
        );
    }

    @Transactional
    public void addFavorite(String userId, String contentId) {
        requirePublished(contentId);
        if (!favorites.existsByUserIdAndContentId(userId, contentId)) {
            favorites.save(new FavoriteEntity(userId, contentId));
        }
    }

    @Transactional
    public void removeFavorite(String userId, String contentId) {
        favorites.findByUserIdAndContentId(userId, contentId).ifPresent(favorites::delete);
    }

    @Transactional(readOnly = true)
    public List<ContentSummary> listFavorites(String userId) {
        Map<String, CategoryEntity> categoryMap = activeCategoriesById();
        return favorites.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(FavoriteEntity::getContentId)
                .map(contents::findById)
                .flatMap(java.util.Optional::stream)
                .filter(content -> "PUBLISHED".equals(content.getStatus()))
                .map(content -> toSummary(content, categoryMap, userId))
                .toList();
    }

    @Transactional
    public void updateHistory(String userId, String contentId, int progressSeconds, boolean completed) {
        requirePublished(contentId);
        ViewingHistoryEntity entry = history.findByUserIdAndContentId(userId, contentId)
                .orElseGet(() -> new ViewingHistoryEntity(userId, contentId, progressSeconds, completed));
        entry.update(progressSeconds, completed);
        history.save(entry);
    }

    @Transactional(readOnly = true)
    public List<HistoryItem> listHistory(String userId) {
        Map<String, CategoryEntity> categoryMap = activeCategoriesById();
        return history.findAllByUserIdOrderByLastViewedAtDesc(userId).stream()
                .map(entry -> contents.findById(entry.getContentId())
                        .filter(content -> "PUBLISHED".equals(content.getStatus()))
                        .map(content -> new HistoryItem(
                                toSummary(content, categoryMap, userId),
                                entry.getProgressSeconds(),
                                entry.isCompleted(),
                                entry.getLastViewedAt()
                        )))
                .flatMap(java.util.Optional::stream)
                .toList();
    }

    private ContentEntity requirePublished(String contentId) {
        return contents.findByIdAndStatus(contentId, "PUBLISHED")
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTENT_NOT_FOUND", "这个内容不存在或正在更新"));
    }

    private Map<String, CategoryEntity> activeCategoriesById() {
        return categories.findAllByActiveTrueOrderBySortOrderAsc().stream()
                .collect(Collectors.toMap(CategoryEntity::getId, Function.identity()));
    }

    private ContentSummary toSummary(ContentEntity content, Map<String, CategoryEntity> categoryMap, String userId) {
        CategoryEntity category = categoryMap.get(content.getCategoryId());
        return new ContentSummary(
                content.getId(), content.getType(), content.getTitle(), content.getSummary(), content.getCoverUrl(),
                category == null ? "未分类" : category.getName(), content.getDifficulty(), content.getDurationMinutes(),
                isFavorite(userId, content.getId())
        );
    }

    private boolean isFavorite(String userId, String contentId) {
        return userId != null && favorites.existsByUserIdAndContentId(userId, contentId);
    }
}
