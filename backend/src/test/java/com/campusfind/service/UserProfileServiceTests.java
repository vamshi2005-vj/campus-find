package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.ClaimRepository;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.LostItemRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class UserProfileServiceTests {
    private FoundItemRepository foundItems;
    private LostItemRepository lostItems;
    private ClaimRepository claims;
    private UserProfileService profiles;

    @BeforeEach
    void setUp() {
        foundItems = mock(FoundItemRepository.class);
        lostItems = mock(LostItemRepository.class);
        claims = mock(ClaimRepository.class);
        profiles = new UserProfileService(foundItems, lostItems, claims);
    }

    @Test
    void returnsAccountDetailsAndOwnActivityInNewestFirstOrder() {
        var user = new User();
        user.setId(7L);
        user.setFullName("Campus Student");
        user.setEmail("student@example.edu");
        user.setRollNumber("R-123");
        user.setRole(UserRole.STUDENT);

        var found = new FoundItem();
        found.setId(11L);
        found.setItemCode("CF-1111");
        found.setCategory(ItemCategory.WALLET);
        found.setPublicSummary("Blue wallet");
        found.setStatus(FoundItemStatus.OPEN);
        found.setFoundLocation("Library");
        ReflectionTestUtils.setField(found, "createdAt", Instant.parse("2026-01-02T00:00:00Z"));

        var lost = new LostItem();
        lost.setId(12L);
        lost.setCategory(ItemCategory.BAG);
        lost.setStatus(LostItemStatus.OPEN);
        lost.setDescription("Black backpack");
        lost.setLostLocation("Cafeteria");
        ReflectionTestUtils.setField(lost, "createdAt", Instant.parse("2026-01-01T00:00:00Z"));

        var claimedItem = new FoundItem();
        claimedItem.setItemCode("CF-2222");
        claimedItem.setCategory(ItemCategory.KEYS);
        claimedItem.setPublicSummary("Silver keyring");
        claimedItem.setFoundLocation("Gym");
        var claim = new Claim();
        claim.setId(13L);
        claim.setFoundItem(claimedItem);
        claim.setStatus(ClaimStatus.COMPLETED);
        ReflectionTestUtils.setField(claim, "createdAt", Instant.parse("2026-01-03T00:00:00Z"));

        when(foundItems.findByFinderOrderByCreatedAtDesc(user)).thenReturn(List.of(found));
        when(lostItems.findByOwnerOrderByCreatedAtDesc(user)).thenReturn(List.of(lost));
        when(claims.findByClaimantOrderByCreatedAtDesc(user)).thenReturn(List.of(claim));

        var result = profiles.getProfile(user);

        assertEquals("student@example.edu", result.email());
        assertEquals("R-123", result.rollNumber());
        assertEquals(List.of("CLAIM", "FOUND_REPORT", "LOST_REPORT"),
                result.history().stream().map(activity -> activity.type()).toList());
        assertEquals("CF-2222", result.history().getFirst().itemCode());
        assertEquals("Silver keyring", result.history().getFirst().itemLabel());
        assertEquals("Blue wallet", result.history().get(1).itemLabel());
        assertEquals("Black backpack", result.history().get(2).itemLabel());
        verify(foundItems).findByFinderOrderByCreatedAtDesc(user);
        verify(lostItems).findByOwnerOrderByCreatedAtDesc(user);
        verify(claims).findByClaimantOrderByCreatedAtDesc(user);
    }
}
