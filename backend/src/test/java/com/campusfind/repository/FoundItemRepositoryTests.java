package com.campusfind.repository;

import com.campusfind.entity.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class FoundItemRepositoryTests {
    @Autowired private FoundItemRepository foundItems;
    @Autowired private UserRepository users;

    @Test
    void publicSearchIncludesAvailableFoundItemsAndSupportsOptionalFilters() {
        var finder = new User();
        finder.setFullName("Finder");
        finder.setEmail("finder@example.edu");
        finder.setPasswordHash("hash");
        users.save(finder);

        foundItems.save(item(finder, "CF-1234", FoundItemStatus.OPEN, "Engineering Library"));
        foundItems.save(item(finder, "CF-1235", FoundItemStatus.PROCESSING, "Engineering Library"));
        foundItems.save(item(finder, "CF-1236", FoundItemStatus.OPEN, "Student Center"));
        foundItems.save(item(finder, "CF-1237", FoundItemStatus.IN_STAFF_CUSTODY, "Engineering Library"));
        foundItems.save(item(finder, "CF-1238", FoundItemStatus.PENDING_DROP_OFF, "Engineering Library"));
        foundItems.save(item(finder, "CF-1239", FoundItemStatus.RETURNED, "Engineering Library"));

        var page = foundItems.searchPublic(ItemCategory.WALLET, "library", "blue", PageRequest.of(0, 20));

        assertEquals(3, page.getTotalElements());
        assertTrue(page.getContent().stream().map(FoundItem::getItemCode)
                .toList().containsAll(java.util.List.of("CF-1234", "CF-1237", "CF-1238")));
    }

    private FoundItem item(User finder, String itemCode, FoundItemStatus status, String location) {
        var item = new FoundItem();
        item.setFinder(finder);
        item.setItemCode(itemCode);
        item.setCategory(ItemCategory.WALLET);
        item.setSubtype("leather wallet");
        item.setBrand("UNKNOWN");
        item.setPrimaryColor("blue");
        item.setPublicSummary("Blue wallet");
        item.setOriginalImageUrl("private-image.jpg");
        item.setFoundLocation(location);
        item.setFoundAt(Instant.now());
        item.setStatus(status);
        return item;
    }
}
