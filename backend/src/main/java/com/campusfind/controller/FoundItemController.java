package com.campusfind.controller;

import com.campusfind.dto.FoundItemDtos.PublicFoundItem;
import com.campusfind.dto.FoundItemDtos.FoundItemDetail;
import com.campusfind.entity.*;
import com.campusfind.service.FoundItemService;
import com.campusfind.service.ImagePrivacyService;
import com.campusfind.service.MatchingService;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/found-items")
public class FoundItemController {
    private final FoundItemService foundItems;
    private final MatchingService matching;
    private final ImagePrivacyService imagePrivacy;

    public FoundItemController(FoundItemService foundItems, MatchingService matching, ImagePrivacyService imagePrivacy) {
        this.foundItems = foundItems; this.matching = matching; this.imagePrivacy = imagePrivacy;
    }

    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public PublicFoundItem create(@AuthenticationPrincipal User finder,
                            @RequestPart("image") MultipartFile image,
                            @RequestParam ItemCategory category,
                            @RequestParam(required=false) String subtype,
                            @RequestParam(required=false) String brand,
                            @RequestParam(required=false) String primaryColor,
                            @RequestParam(required=false) String notes,
                            @RequestParam(required=false) String rollHint,
                            @RequestParam String foundLocation,
                            @RequestParam(required=false) Instant foundAt,
                            @RequestParam(required=false) CustodyHolder custodyHolder) {
        return foundItems.toPublic(foundItems.create(finder,image,category,subtype,brand,primaryColor,notes,rollHint,
                foundLocation,foundAt,custodyHolder));
    }

    @GetMapping
    public Page<PublicFoundItem> feed(@RequestParam(required=false) ItemCategory category,
                                      @RequestParam(required=false) String location,
                                      @RequestParam(required=false) String search,
                                      @RequestParam(defaultValue="0") int page,
                                      @RequestParam(defaultValue="20") int size) {
        return foundItems.publicFeed(category, location, search, PageRequest.of(page,size));
    }

    @GetMapping("/{id}")
    public FoundItemDetail get(@PathVariable Long id) {
        var item = foundItems.get(id);
        var publicItem = foundItems.toPublic(item);
        return new FoundItemDetail(publicItem.id(), publicItem.itemCode(), publicItem.category(), publicItem.subtype(),
                publicItem.brand(), publicItem.primaryColor(), publicItem.publicSummary(), publicItem.blurredImageUrl(),
                publicItem.custodyHolder(), publicItem.status(), publicItem.foundLocation(), publicItem.foundAt(),
                matching.matchesForFound(item));
    }

    @GetMapping("/{id}/blurred-image")
    public ResponseEntity<Resource> blurred(@PathVariable Long id) {
        String reference = foundItems.blurredImagePath(id);
        return ResponseEntity.ok().contentType(imagePrivacy.mediaType(reference))
                .body(imagePrivacy.previewResource(reference));
    }

    @GetMapping("/{id}/original-image")
    public ResponseEntity<Resource> original(@PathVariable Long id, @AuthenticationPrincipal User requester) {
        var item = foundItems.get(id);
        if (!foundItems.canViewOriginal(item, requester))
            return ResponseEntity.status(403).build();
        return ResponseEntity.ok().contentType(imagePrivacy.mediaType(item.getOriginalImageUrl()))
                .body(imagePrivacy.originalResource(item.getOriginalImageUrl()));
    }

    @GetMapping("/{id}/custody-logs")
    public java.util.List<CustodyLog> timeline(@PathVariable Long id) { return foundItems.custodyTimeline(id); }

    @PostMapping("/{id}/request-drop-off")
    public Map<String,Object> dropOff(@PathVariable Long id, @AuthenticationPrincipal User finder,
                                      @RequestParam CustodyHolder destination) {
        foundItems.requestDropOff(finder,id,destination);
        return Map.of("success",true,"destination",destination);
    }
}
