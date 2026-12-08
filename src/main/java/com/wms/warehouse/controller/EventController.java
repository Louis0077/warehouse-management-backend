package com.wms.warehouse.controller;

import com.wms.warehouse.dto.EventResponse;
import com.wms.warehouse.service.EventService;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/events")
public class EventController {

    private final EventService events;

    public EventController(EventService events) {
        this.events = events;
    }

    @GetMapping
    public List<EventResponse> getEvents(@RequestParam(name = "productId", required = false) Long productId,
                                         Pageable page) {
        return events.newest(productId, page);
    }
}
