
package com.wms.warehouse.controller;

import com.wms.warehouse.dto.OrderRequest;
import com.wms.warehouse.dto.OrderResponse;
import com.wms.warehouse.exception.InsufficientStockException;
import com.wms.warehouse.service.OrderKeyService;
import com.wms.warehouse.service.OrderService;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    private final OrderKeyService orderKeys;

    private final Counter placed;
    private final Counter refused;

    public OrderController(OrderService orderService, OrderKeyService orderKeys, MeterRegistry metrics) {
        this.orderService = orderService;
        this.orderKeys = orderKeys;
        this.placed = metrics.counter("orders.placed");
        this.refused = metrics.counter("orders.refused");
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody OrderRequest request,
            Principal principal) {

        String username = principal.getName();
        String token = orderKeys.claim(username, key);
        try {
            OrderResponse order = orderService.createOrder(request);
            placed.increment();
            return ResponseEntity.status(HttpStatus.CREATED).body(order);
        } catch (InsufficientStockException exception) {
            refused.increment();
            orderKeys.release(username, key, token);
            throw exception;
        } catch (ResponseStatusException exception) {
            orderKeys.release(username, key, token);
            throw exception;
        }
    }

    @GetMapping
    public List<OrderResponse> getAllOrders(@PageableDefault(sort = "id") Pageable page) {
        return orderService.getAllOrders(page);
    }

    @GetMapping("/{id}")
    public OrderResponse getOrderById(
            @PathVariable Long id) {

        return orderService.getOrderById(id);
    }

    @PostMapping("/{id}/complete")
    public OrderResponse completeOrder(
            @PathVariable Long id) {

        return orderService.completeOrder(id);
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancelOrder(
            @PathVariable Long id) {

        return orderService.cancelOrder(id);
    }
}
