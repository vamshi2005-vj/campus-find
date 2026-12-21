package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.ClaimRepository;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.LostItemRepository;
import com.campusfind.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Transactional
class UserProfileServiceIntegrationTests {
    @Autowired private UserProfileService profiles;
    @Autowired private UserRepository users;
    @Autowired private FoundItemRepository foundItems;
    @Autowired private LostItemRepository lostItems;
    @Autowired private ClaimRepository claims;

    @Test
    void profileLoadsOwnReportsAndClaimsWithoutOtherUsersHistory() {
        var owner = users.save(user("owner@example.edu"));
        var otherUser = users.save(user("other@example.edu"));
        var foundEntity = foundItem(owner, "CF-1234", Instant.parse("2026-01-02T00:00:00Z"));
        foundEntity.setPublicSummary("Blue wallet");
        ReflectionTestUtils.setField(foundEntity, "createdAt", null);
        var found = foundItems.save(foundEntity);
        foundItems.save(foundItem(otherUser, "CF-5678", Instant.parse("2026-01-03T00:00:00Z")));
        var lostEntity = lostItem(owner, Instant.parse("2026-01-01T00:00:00Z"));
        ReflectionTestUtils.setField(lostEntity, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));
        lostItems.save(lostEntity);
        lostItems.save(lostItem(otherUser, Instant.parse("2026-01-04T00:00:00Z")));

        var claim = new Claim();
        claim.setClaimant(owner);
        claim.setFoundItem(found);
        claim.setStatus(ClaimStatus.COMPLETED);
        ReflectionTestUtils.setField(claim, "createdAt", Instant.parse("2026-01-03T00:00:00Z"));
        claims.save(claim);

        var result = profiles.getProfile(owner);

        assertEquals("owner@example.edu", result.email());
        assertEquals(3, result.history().size());
        assertEquals("CLAIM", result.history().getFirst().type());
        assertEquals("CF-1234", result.history().getFirst().itemCode());
        assertEquals("FOUND_REPORT", result.history().get(1).type());
        assertEquals("Blue wallet", result.history().get(1).itemLabel());
        assertEquals("LOST_REPORT", result.history().get(2).type());
    }

    private User user(String email) {
        var user = new User();
        user.setFullName("Campus Student");
        user.setEmail(email);
        user.setPasswordHash("test-hash");
        user.setRole(UserRole.STUDENT);
        return user;
    }

    private FoundItem foundItem(User finder, String itemCode, Instant foundAt) {
        var item = new FoundItem();
        item.setFinder(finder);
        item.setItemCode(itemCode);
        item.setCategory(ItemCategory.WALLET);
        item.setStatus(FoundItemStatus.OPEN);
        item.setFoundLocation("Library");
        item.setFoundAt(foundAt);
        item.setOriginalImageUrl("private-image.jpg");
        return item;
    }

    private LostItem lostItem(User owner, Instant lostAt) {
        var item = new LostItem();
        item.setOwner(owner);
        item.setCategory(ItemCategory.BAG);
        item.setStatus(LostItemStatus.OPEN);
        item.setDescription("Test description");
        item.setLostLocation("Cafeteria");
        item.setLostAt(lostAt);
        return item;
    }
}
