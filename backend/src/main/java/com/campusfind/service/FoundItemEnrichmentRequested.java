package com.campusfind.service;

import com.campusfind.entity.ItemCategory;

public record FoundItemEnrichmentRequested(
        Long itemId,
        String imagePath,
        ItemCategory category,
        String subtype,
        String brand,
        String primaryColor,
        String notes,
        String rollHint) {}
