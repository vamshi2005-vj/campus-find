package com.campusfind.repository;

import com.campusfind.entity.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface FoundItemRepository extends JpaRepository<FoundItem, Long> {
    Optional<FoundItem> findByItemCode(String itemCode);
    List<FoundItem> findByFinderOrderByCreatedAtDesc(User finder);
    Page<FoundItem> findByCategoryAndStatus(ItemCategory category, FoundItemStatus status, Pageable pageable);
    @Query("""
        select f from FoundItem f
        where f.status = com.campusfind.entity.FoundItemStatus.OPEN
          and (:category is null or f.category = :category)
          and (:location is null or lower(f.foundLocation) like lower(concat('%', :location, '%')))
          and (:search is null or lower(f.publicSummary) like lower(concat('%', :search, '%'))
               or lower(f.subtype) like lower(concat('%', :search, '%'))
               or lower(f.brand) like lower(concat('%', :search, '%')))
        """)
    Page<FoundItem> searchPublic(@Param("category") ItemCategory category,
                                 @Param("location") String location,
                                 @Param("search") String search,
                                 Pageable pageable);
    List<FoundItem> findByStatusAndCategoryAndFoundAtAfter(FoundItemStatus status, ItemCategory category, Instant foundAt);
}
