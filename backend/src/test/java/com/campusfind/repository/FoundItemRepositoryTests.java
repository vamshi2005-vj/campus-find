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
    void publicSearchFiltersToOpenItemsAndSupportsOptionalFilters() {
        var finder = new User();
        finder.setFullName("Finder");
        finder.setEmail("finder@example.edu");
        finder.setPasswordHash("hash");
        users.save(finder);

        foundItems.save(item(finder, "CF-1234", FoundItemStatus.OPEN, "Engineering Library"));
        foundItems.save(item(finder, "CF-1235", FoundItemStatus.PROCESSING, "Engineering Library"));
        foundItems.save(item(finder, "CF-1236", FoundItemStatus.OPEN, "Student Center"));

        var page = foundItems.searchPublic(ItemCategory.WALLET, "library", "blue", PageRequest.of(0, 20));

        assertEquals(1, page.getTotalElements());
        assertEquals("CF-1234", page.getContent().getFirst().getItemCode());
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
