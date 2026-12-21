package com.campusfind.service;

import com.campusfind.dto.FoundItemDtos.*;
import com.campusfind.entity.*;
import com.campusfind.repository.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.security.SecureRandom;

@Service
public class FoundItemService {
    private final FoundItemRepository foundItems;
    private final CustodyLogRepository custodyLogs;
    private final ClaimRepository claims;
    private final ImagePrivacyService imagePrivacy;
    private final ApplicationEventPublisher events;
    private static final SecureRandom RANDOM = new SecureRandom();

    public FoundItemService(FoundItemRepository foundItems, CustodyLogRepository custodyLogs,
                            ClaimRepository claims, ImagePrivacyService imagePrivacy,
                            ApplicationEventPublisher events) {
        this.foundItems = foundItems; this.custodyLogs = custodyLogs; this.claims = claims;
        this.imagePrivacy = imagePrivacy; this.events = events;
    }

    @Transactional
    public FoundItem create(User finder, MultipartFile image, ItemCategory category, String subtype,
                            String brand, String primaryColor, String notes, String rollHint,
                            String location, Instant foundAt, CustodyHolder custodyHolder) {
        if (image == null || image.isEmpty()) throw new IllegalArgumentException("Image is required");
        String itemCode = nextItemCode();
        var item = new FoundItem();
        item.setFinder(finder); item.setItemCode(itemCode); item.setCategory(category);
        item.setSubtype(blank(categoryFallback(subtype))); item.setBrand(blank(categoryFallback(brand)));
        item.setPrimaryColor(blank(categoryFallback(primaryColor))); item.setFoundLocation(location);
        item.setFoundAt(foundAt == null ? Instant.now() : foundAt);
        item.setCustodyHolder(custodyHolder == null ? CustodyHolder.FINDER : custodyHolder);
        item.setStatus(custodyHolder == CustodyHolder.SECURITY_DESK || custodyHolder == CustodyHolder.ADMIN_BLOCK
                ? FoundItemStatus.PENDING_DROP_OFF : FoundItemStatus.OPEN);
        item.setDropOffDeadline(item.getStatus() == FoundItemStatus.PENDING_DROP_OFF ? Instant.now().plusSeconds(48*60*60) : null);
        boolean isIdBased = category == ItemCategory.ID_CARD || category == ItemCategory.CERTIFICATE;
        item.setOriginalImageUrl(imagePrivacy.saveOriginal(image, itemCode));
        item.setBlurredImageUrl(isIdBased
                ? imagePrivacy.createDocumentPreview(item.getOriginalImageUrl(), itemCode)
                : imagePrivacy.createBlurredPreview(item.getOriginalImageUrl(), itemCode));
        foundItems.save(item);
        var log = new CustodyLog();
        log.setFoundItem(item); log.setFromHolder(CustodyHolder.NONE); log.setToHolder(item.getCustodyHolder());
        log.setActionType(item.getStatus() == FoundItemStatus.PENDING_DROP_OFF ? CustodyAction.DROP_OFF_REQUESTED : CustodyAction.REPORTED);
        log.setHandledBy(finder); log.setNotes(notes);
        custodyLogs.save(log);
        events.publishEvent(new FoundItemEnrichmentRequested(item.getId(), item.getOriginalImageUrl(),
                category, subtype, brand, primaryColor, notes, rollHint));
        return item;
    }

    private String nextItemCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = "CF-" + (1000 + RANDOM.nextInt(9000));
            if (foundItems.findByItemCode(candidate).isEmpty()) return candidate;
        }
        throw new IllegalStateException("Unable to allocate a unique found-item code");
    }

    public Page<PublicFoundItem> publicFeed(ItemCategory category, String location, String search, Pageable pageable) {
        return foundItems.searchPublic(category, blankToNull(location), blankToNull(search), pageable)
                .map(this::toPublic);
    }

    public FoundItem get(Long id) { return foundItems.findById(id).orElseThrow(() -> new IllegalArgumentException("Found item not found")); }

    public PublicFoundItem toPublic(FoundItem item) {
        if ((item.getCategory() == ItemCategory.ID_CARD || item.getCategory() == ItemCategory.CERTIFICATE) &&
                item.getBlurredImageUrl() == null) {
            item.setBlurredImageUrl(imagePrivacy.createDocumentPreview(item.getOriginalImageUrl(), item.getItemCode()));
            foundItems.save(item);
        }
        String previewUrl = item.getBlurredImageUrl() == null ? null : imagePrivacy.publicPreviewUrl(item.getBlurredImageUrl());
        if (previewUrl == null && item.getBlurredImageUrl() != null) {
            previewUrl = "/api/found-items/" + item.getId() + "/blurred-image";
        }
        return new PublicFoundItem(item.getId(), item.getItemCode(), item.getCategory(), item.getSubtype(),
                item.getBrand(), item.getPrimaryColor(), item.getPublicSummary(),
                previewUrl,
                item.getCustodyHolder(), item.getStatus(), item.getFoundLocation(), item.getFoundAt());
    }

    public String blurredImagePath(Long id) {
        FoundItem item = get(id);
        if (item.getBlurredImageUrl() == null) toPublic(item);
        if (item.getBlurredImageUrl() == null) throw new IllegalArgumentException("Preview image is not available");
        return item.getBlurredImageUrl();
    }

    public boolean canViewOriginal(FoundItem item, User requester) {
        if (requester == null) return false;
        if (item.getFinder().getId().equals(requester.getId()) ||
            requester.getRole() == UserRole.STAFF || requester.getRole() == UserRole.ADMIN) return true;
        return claims.findByFoundItem(item).stream().anyMatch(claim ->
                claim.getClaimant().getId().equals(requester.getId()) &&
                (claim.getStatus() == ClaimStatus.APPROVED || claim.getStatus() == ClaimStatus.COMPLETED));
    }

    public void requestDropOff(User finder, Long id, CustodyHolder destination) {
        if (destination != CustodyHolder.SECURITY_DESK && destination != CustodyHolder.ADMIN_BLOCK)
            throw new IllegalArgumentException("Destination must be SECURITY_DESK or ADMIN_BLOCK");
        var item = get(id);
        if (!item.getFinder().getId().equals(finder.getId())) throw new IllegalArgumentException("Only the finder can request drop-off");
        item.setCustodyHolder(destination); item.setStatus(FoundItemStatus.PENDING_DROP_OFF);
        item.setDropOffDeadline(Instant.now().plusSeconds(48*60*60));
        foundItems.save(item);
        var log = new CustodyLog();
        log.setFoundItem(item); log.setFromHolder(CustodyHolder.FINDER); log.setToHolder(destination);
        log.setActionType(CustodyAction.DROP_OFF_REQUESTED); log.setHandledBy(finder);
        log.setNotes("Finder requested physical desk drop-off");
        custodyLogs.save(log);
    }

    public List<CustodyLog> custodyTimeline(Long id) {
        return custodyLogs.findByFoundItemOrderByChangedAtAsc(get(id));
    }

    private static String blank(String value) { return value == null || value.isBlank() ? "UNKNOWN" : value.trim(); }
    private static String categoryFallback(String value) { return value == null ? "UNKNOWN" : value; }
    private static String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
