package com.campusfind.controller;

import com.campusfind.dto.FoundItemDtos.*;
import com.campusfind.entity.LostItem;
import com.campusfind.entity.User;
import com.campusfind.service.LostItemService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lost-items")
public class LostItemController {
    private final LostItemService lostItems;

    public LostItemController(LostItemService lostItems) { this.lostItems = lostItems; }

    @PostMapping
    public Object create(@AuthenticationPrincipal User owner, @RequestBody LostItemRequest request) {
        var item = lostItems.create(owner, request);
        return java.util.Map.of("item", item, "matches", lostItems.matches(item.getId()));
    }

    @GetMapping
    public List<LostItem> ownReports(@AuthenticationPrincipal User owner) { return lostItems.ownReports(owner); }

    @GetMapping("/{id}")
    public LostItem get(@PathVariable Long id) { return lostItems.get(id); }

    @GetMapping("/{id}/matches")
    public List<MatchResponse> matches(@PathVariable Long id) { return lostItems.matches(id); }

    @PatchMapping("/{id}/found")
    public ResponseEntity<Void> markFound(@AuthenticationPrincipal User owner, @PathVariable Long id) {
        lostItems.markFound(owner, id);
        return ResponseEntity.noContent().build();
    }
}
