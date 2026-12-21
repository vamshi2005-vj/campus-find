package com.campusfind.controller;

import com.campusfind.entity.*;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.CustodyLogRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/staff/items")
@PreAuthorize("hasAnyRole('STAFF','ADMIN')")
public class StaffCustodyController {
    private final FoundItemRepository foundItems;
    private final CustodyLogRepository custodyLogs;

    public StaffCustodyController(FoundItemRepository foundItems, CustodyLogRepository custodyLogs) {
        this.foundItems=foundItems; this.custodyLogs=custodyLogs;
    }

    @GetMapping
    public List<FoundItem> list() {
        return foundItems.findAll().stream()
                .filter(item->item.getStatus()==FoundItemStatus.PENDING_DROP_OFF ||
                              item.getStatus()==FoundItemStatus.IN_STAFF_CUSTODY ||
                              item.getStatus()==FoundItemStatus.CLAIM_APPROVED &&
                                      item.getDropOffDeadline()!=null)
                .toList();
    }

    @PostMapping("/{id}/receive")
    public FoundItem receive(@PathVariable Long id, @AuthenticationPrincipal User staff,
                             @RequestParam(required=false) CustodyHolder desk) {
        var item=foundItems.findById(id).orElseThrow(()->new IllegalArgumentException("Found item not found"));
        var destination=desk==null?CustodyHolder.SECURITY_DESK:desk;
        if(destination!=CustodyHolder.SECURITY_DESK && destination!=CustodyHolder.ADMIN_BLOCK)
            throw new IllegalArgumentException("Invalid staff desk");
        var previous=item.getCustodyHolder();
        item.setCustodyHolder(destination);
        if(item.getStatus()!=FoundItemStatus.CLAIM_APPROVED)
            item.setStatus(FoundItemStatus.IN_STAFF_CUSTODY);
        item.setDropOffDeadline(null);
        foundItems.save(item);
        var log=new CustodyLog(); log.setFoundItem(item); log.setFromHolder(previous);
        log.setToHolder(destination); log.setActionType(CustodyAction.RECEIVED_AT_DESK);
        log.setHandledBy(staff); log.setNotes("Physical item received at staff desk");
        custodyLogs.save(log);
        return item;
    }
}
