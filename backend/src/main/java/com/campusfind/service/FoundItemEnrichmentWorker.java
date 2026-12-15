package com.campusfind.service;

import com.campusfind.entity.FoundItemStatus;
import com.campusfind.entity.ItemCategory;
import com.campusfind.repository.FoundItemRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FoundItemEnrichmentWorker {
    private static final Logger log = LoggerFactory.getLogger(FoundItemEnrichmentWorker.class);
    private final FoundItemRepository foundItems;
    private final AiExtractionService ai;

    public FoundItemEnrichmentWorker(FoundItemRepository foundItems, AiExtractionService ai) {
        this.foundItems = foundItems;
        this.ai = ai;
    }

    @Async
    @Transactional
    public void enrich(FoundItemEnrichmentRequested event) {
        var item = foundItems.findById(event.itemId()).orElse(null);
        if (item == null) {
            log.warn("Found item {} disappeared before AI enrichment", event.itemId());
            return;
        }

        var extraction = ai.extract(event.imagePath(), event.category(), event.subtype(), event.brand(),
                event.primaryColor(), event.notes(), event.rollHint());
        item.setCategory(extraction.category());
        item.setSubtype(extraction.subtype());
        item.setBrand(extraction.brand());
        item.setPrimaryColor(extraction.primaryColor());
        item.setPublicSummary(extraction.publicSummary());
        if (!isIdBased(item.getCategory())) {
            item.setPrivateDetails(extraction.privateDetails());
        }
        item.setDetectedRollNumber(extraction.detectedRollNumber());
        if (item.getStatus() == FoundItemStatus.PROCESSING) item.setStatus(FoundItemStatus.OPEN);
    }

    private static boolean isIdBased(ItemCategory category) {
        return category == ItemCategory.ID_CARD || category == ItemCategory.CERTIFICATE;
    }
}
