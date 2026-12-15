package com.campusfind.service;

import com.campusfind.dto.FoundItemDtos.*;
import com.campusfind.entity.*;
import com.campusfind.repository.LostItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class LostItemService {
    private final LostItemRepository lostItems;
    private final MatchingService matching;

    public LostItemService(LostItemRepository lostItems, MatchingService matching) {
        this.lostItems = lostItems; this.matching = matching;
    }

    @Transactional
    public LostItem create(User owner, LostItemRequest request) {
        var item = new LostItem();
        item.setOwner(owner); item.setCategory(request.category()); item.setSubtype(blank(request.subtype()));
        item.setBrand(blank(request.brand())); item.setPrimaryColor(blank(request.primaryColor()));
        item.setDescription(request.description()); item.setCleanSummary(request.description());
        item.setLostLocation(request.lostLocation());
        item.setLostAt(request.lostAt() == null ? Instant.now() : request.lostAt());
        item.setStatus(LostItemStatus.OPEN);
        return lostItems.save(item);
    }

    public List<LostItem> ownReports(User owner) { return lostItems.findByOwnerOrderByCreatedAtDesc(owner); }
    public LostItem get(Long id) { return lostItems.findById(id).orElseThrow(() -> new IllegalArgumentException("Lost item not found")); }
    public List<MatchResponse> matches(Long id) { return matching.matchesForLost(get(id)); }
    private static String blank(String value) { return value == null || value.isBlank() ? "UNKNOWN" : value.trim(); }
}
