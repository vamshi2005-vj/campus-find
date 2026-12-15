package com.campusfind.service;

import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class FoundItemEnrichmentListener {
    private final FoundItemEnrichmentWorker worker;

    public FoundItemEnrichmentListener(FoundItemEnrichmentWorker worker) {
        this.worker = worker;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnrichmentRequested(FoundItemEnrichmentRequested event) {
        worker.enrich(event);
    }
}
