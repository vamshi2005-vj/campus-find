package com.campusfind.repository;

import com.campusfind.entity.LostItem;
import com.campusfind.entity.LostItemStatus;
import com.campusfind.entity.ItemCategory;
import com.campusfind.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.time.Instant;

public interface LostItemRepository extends JpaRepository<LostItem, Long> {
    List<LostItem> findByOwnerOrderByCreatedAtDesc(User owner);
    List<LostItem> findByStatus(LostItemStatus status);
    List<LostItem> findByStatusAndCategoryAndLostAtAfter(LostItemStatus status, ItemCategory category, Instant lostAt);
}
