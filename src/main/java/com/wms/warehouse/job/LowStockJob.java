package com.wms.warehouse.job;

import com.wms.warehouse.entity.Event;
import com.wms.warehouse.repository.EventRepository;
import com.wms.warehouse.repository.InventoryRepository;
import com.wms.warehouse.service.EventService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "warehouse.worker.enabled", havingValue = "true", matchIfMissing = true)
public class LowStockJob {

    private final EventRepository events;
    private final InventoryRepository inventory;
    private final EventService eventService;
    private final int threshold;
    private final int batchSize;

    public LowStockJob(EventRepository events, InventoryRepository inventory, EventService eventService,
                       @Value("${warehouse.worker.threshold}") int threshold,
                       @Value("${warehouse.worker.batch-size}") int batchSize) {
        this.events = events;
        this.inventory = inventory;
        this.eventService = eventService;
        this.threshold = threshold;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${warehouse.worker.delay}")
    @Transactional
    public void checkLowStock() {
        for (Event removal : events.findUncheckedStockRemovals(batchSize)) {
            if (events.markStockRemovalChecked(removal.getId()) == 1) {
                long remaining = inventory.totalQuantityForProduct(removal.getProductId());
                if (remaining < threshold) {
                    eventService.record("LOW_STOCK", removal.getProductId(), Math.toIntExact(remaining));
                }
            }
        }
    }
}
