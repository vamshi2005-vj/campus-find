package com.campusfind.service;

import com.campusfind.dto.FoundItemDtos.MatchResponse;
import com.campusfind.dto.FoundItemDtos.LostMatchResponse;
import com.campusfind.entity.*;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.LostItemRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

@Service
public class MatchingService {
    private final FoundItemRepository foundItems;
    private final LostItemRepository lostItems;

    public MatchingService(FoundItemRepository foundItems, LostItemRepository lostItems) {
        this.foundItems = foundItems; this.lostItems = lostItems;
    }

    public List<LostMatchResponse> matchesForFound(FoundItem found) {
        return lostItems.findByStatusAndCategoryAndLostAtAfter(LostItemStatus.OPEN, found.getCategory(),
                        Instant.now().minus(14, ChronoUnit.DAYS)).stream()
                .map(lost -> new LostMatchResponse(lost.getId(), score(lost, found),
                        lost.getCleanSummary(), lost.getCategory(), lost.getLostLocation(), lost.getLostAt()))
                .filter(match -> match.score() > 0)
                .sorted(Comparator.comparingInt(LostMatchResponse::score).reversed())
                .limit(10)
                .toList();
    }

    public List<MatchResponse> matchesForLost(LostItem lost) {
        var candidates = foundItems.findByStatusAndCategoryAndFoundAtAfter(
                FoundItemStatus.OPEN, lost.getCategory(), Instant.now().minus(14, ChronoUnit.DAYS));
        return candidates.stream()
                .map(found -> new MatchResponse(found.getId(), found.getItemCode(), score(lost, found),
                        found.getPublicSummary(), found.getBlurredImageUrl(),
                        found.getFoundLocation(), found.getFoundAt()))
                .filter(match -> match.score() > 0)
                .sorted(Comparator.comparingInt(MatchResponse::score).reversed())
                .limit(10)
                .toList();
    }

    private int score(LostItem lost, FoundItem found) {
        int score = 20;
        if (lost.getSubtype() != null && lost.getSubtype().equalsIgnoreCase(found.getSubtype())) score += 30;
        if (!"UNKNOWN".equalsIgnoreCase(lost.getBrand()) &&
                lost.getBrand().equalsIgnoreCase(found.getBrand())) score += 25;
        if (!"UNKNOWN".equalsIgnoreCase(lost.getPrimaryColor()) &&
                lost.getPrimaryColor().equalsIgnoreCase(found.getPrimaryColor())) score += 15;
        if (lost.getLostLocation() != null && found.getFoundLocation() != null &&
                lost.getLostLocation().toLowerCase().contains(found.getFoundLocation().toLowerCase())) score += 10;
        return score;
    }
}
