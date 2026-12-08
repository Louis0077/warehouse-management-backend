package com.wms.warehouse.repository;

import com.wms.warehouse.entity.Event;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EventRepository extends JpaRepository<Event, Long> {

    Page<Event> findByProductId(Long productId, Pageable page);

    @Query(value = """
            SELECT e.* FROM events e
            WHERE e.type = 'STOCK_REMOVED'
              AND NOT EXISTS (SELECT 1 FROM low_stock_checks c WHERE c.event_id = e.id)
            ORDER BY e.id
            LIMIT :batchSize
            """, nativeQuery = true)
    List<Event> findUncheckedStockRemovals(@Param("batchSize") int batchSize);

    @Modifying
    @Query(value = """
            INSERT INTO low_stock_checks (event_id)
            VALUES (:eventId)
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int markStockRemovalChecked(@Param("eventId") Long eventId);
}
