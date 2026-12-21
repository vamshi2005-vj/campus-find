package com.campusfind.service;

import com.campusfind.dto.UserProfileDtos.Activity;
import com.campusfind.dto.UserProfileDtos.ProfileResponse;
import com.campusfind.entity.FoundItem;
import com.campusfind.entity.User;
import com.campusfind.repository.ClaimRepository;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.LostItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;

@Service
public class UserProfileService {
    private final FoundItemRepository foundItems;
    private final LostItemRepository lostItems;
    private final ClaimRepository claims;

    public UserProfileService(FoundItemRepository foundItems, LostItemRepository lostItems,
                              ClaimRepository claims) {
        this.foundItems = foundItems;
        this.lostItems = lostItems;
        this.claims = claims;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(User user) {
        var history = new ArrayList<Activity>();
        foundItems.findByFinderOrderByCreatedAtDesc(user).forEach(item ->
                history.add(new Activity(item.getId(), "FOUND_REPORT", item.getItemCode(), foundLabel(item),
                        item.getCategory().name(), item.getStatus().name(), item.getFoundLocation(),
                        occurredAt(item.getCreatedAt(), item.getFoundAt()))));
        lostItems.findByOwnerOrderByCreatedAtDesc(user).forEach(item ->
                history.add(new Activity(item.getId(), "LOST_REPORT", null, item.getDescription(),
                        item.getCategory().name(), item.getStatus().name(), item.getLostLocation(),
                        occurredAt(item.getCreatedAt(), item.getLostAt()))));
        claims.findByClaimantOrderByCreatedAtDesc(user).forEach(claim -> {
            var item = claim.getFoundItem();
            history.add(new Activity(claim.getId(), "CLAIM", item.getItemCode(), foundLabel(item),
                    item.getCategory().name(), claim.getStatus().name(), item.getFoundLocation(),
                    occurredAt(claim.getCreatedAt(), item.getFoundAt())));
        });
        history.sort(Comparator.comparing(Activity::occurredAt,
                Comparator.nullsLast(Comparator.reverseOrder())));

        return new ProfileResponse(user.getId(), user.getFullName(), user.getEmail(),
                user.getRollNumber(), user.getRole(), user.getCreatedAt(), history);
    }

    private static Instant occurredAt(Instant createdAt, Instant fallback) {
        return createdAt == null ? fallback : createdAt;
    }

    private static String foundLabel(FoundItem item) {
        var summary = item.getPublicSummary();
        return summary == null || summary.isBlank()
                ? item.getBrand() + " " + item.getSubtype()
                : summary;
    }
}
