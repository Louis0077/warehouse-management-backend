package com.wms.warehouse.service;

import com.wms.warehouse.dto.EventResponse;
import com.wms.warehouse.entity.Event;
import com.wms.warehouse.repository.EventRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class EventService {

    private final EventRepository events;

    public EventService(EventRepository events) {
        this.events = events;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(String type, Long productId, int quantity) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication == null ? "system" : authentication.getName();
        events.save(new Event(type, productId, quantity, username, Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<EventResponse> newest(Long productId, Pageable page) {
        Pageable newestFirst = PageRequest.of(page.getPageNumber(), page.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<Event> results = productId == null
                ? events.findAll(newestFirst)
                : events.findByProductId(productId, newestFirst);

        return results.stream()
                .map(event -> new EventResponse(event.getId(), event.getType(), event.getProductId(),
                        event.getQuantity(), event.getUsername(), event.getCreatedAt()))
                .toList();
    }
}
