package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.CustodyLogRepository;
import com.campusfind.repository.FoundItemRepository;
import com.campusfind.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class ScheduledCustodyJob {
    private final FoundItemRepository foundItems;
    private final CustodyLogRepository custodyLogs;
    private final UserRepository users;

    public ScheduledCustodyJob(FoundItemRepository foundItems, CustodyLogRepository custodyLogs, UserRepository users) {
        this.foundItems=foundItems; this.custodyLogs=custodyLogs; this.users=users;
    }

    @Scheduled(fixedDelay=3600000)
    @Transactional
    public void expireDropOffRequests() {
        Instant now=Instant.now();
        for(var item: foundItems.findAll()) {
            if(item.getStatus()==FoundItemStatus.PENDING_DROP_OFF &&
               item.getDropOffDeadline()!=null && now.isAfter(item.getDropOffDeadline())) {
                var previous=item.getCustodyHolder();
                item.setCustodyHolder(CustodyHolder.FINDER); item.setStatus(FoundItemStatus.OPEN);
                item.setDropOffDeadline(null); foundItems.save(item);
                var log=new CustodyLog(); log.setFoundItem(item); log.setFromHolder(previous);
                log.setToHolder(CustodyHolder.FINDER); log.setActionType(CustodyAction.REVERTED_TO_FINDER);
                log.setHandledBy(item.getFinder()); log.setNotes("Drop-off deadline expired");
                custodyLogs.save(log);
            }
        }
    }
}
