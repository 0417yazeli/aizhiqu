package com.zhiqu.server.content;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

interface CategoryRepository extends JpaRepository<CategoryEntity, String> {
    List<CategoryEntity> findAllByActiveTrueOrderBySortOrderAsc();
    Optional<CategoryEntity> findBySlugAndActiveTrue(String slug);
}

interface ContentRepository extends JpaRepository<ContentEntity, String> {
    List<ContentEntity> findAllByStatus(String status, Sort sort);
    Optional<ContentEntity> findByIdAndStatus(String id, String status);
}

interface FavoriteRepository extends JpaRepository<FavoriteEntity, String> {
    boolean existsByUserIdAndContentId(String userId, String contentId);
    Optional<FavoriteEntity> findByUserIdAndContentId(String userId, String contentId);
    List<FavoriteEntity> findAllByUserIdOrderByCreatedAtDesc(String userId);
}

interface ViewingHistoryRepository extends JpaRepository<ViewingHistoryEntity, String> {
    Optional<ViewingHistoryEntity> findByUserIdAndContentId(String userId, String contentId);
    List<ViewingHistoryEntity> findAllByUserIdOrderByLastViewedAtDesc(String userId);
}
