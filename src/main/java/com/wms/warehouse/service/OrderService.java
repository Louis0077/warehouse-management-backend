
package com.wms.warehouse.service;

import com.wms.warehouse.dto.OrderRequest;
import com.wms.warehouse.dto.OrderResponse;
import com.wms.warehouse.dto.StockRequest;

import com.wms.warehouse.entity.*;
import com.wms.warehouse.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final InventoryService inventoryService;
    private final EventService eventService;

    public OrderService(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            InventoryService inventoryService,
            EventService eventService) {

        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.inventoryService = inventoryService;
        this.eventService = eventService;
    }

    @Transactional
    public OrderResponse createOrder(OrderRequest request) {

        Warehouse warehouse = warehouseRepository
                .findById(request.warehouseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Warehouse not found"));

        CustomerOrder order = new CustomerOrder(
                warehouse, request.customerName());

        for (OrderRequest.Item item : request.items()) {

            Product product = productRepository
                    .findById(item.productId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Product not found"));

            inventoryService.removeStock(
                    new StockRequest(
                            item.productId(),
                            request.warehouseId(),
                            item.quantity()
                    )
            );

            OrderItem orderItem = new OrderItem(
                    product,
                    item.quantity(),
                    product.getPrice()
            );

            order.addItem(orderItem);
        }

        CustomerOrder savedOrder = orderRepository.save(order);
        recordOrderEvents("ORDER_PLACED", savedOrder);
        return toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders(Pageable page) {

        return orderRepository.findAll(page)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderById(Long id) {
        return toResponse(findOrder(id));
    }

    @Transactional
    public OrderResponse completeOrder(Long id) {

        CustomerOrder order = findOrder(id);

        checkPending(order);

        order.setStatus(OrderStatus.COMPLETED);
        recordOrderEvents("ORDER_COMPLETED", order);

        return toResponse(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse cancelOrder(Long id) {

        CustomerOrder order = findOrder(id);

        checkPending(order);

        for (OrderItem item : order.getItems()) {

            inventoryService.addStock(
                    new StockRequest(
                            item.getProduct().getId(),
                            order.getWarehouse().getId(),
                            item.getQuantity()
                    )
            );
        }

        order.setStatus(OrderStatus.CANCELLED);
        recordOrderEvents("ORDER_CANCELLED", order);

        return toResponse(orderRepository.save(order));
    }

    private void recordOrderEvents(String type, CustomerOrder order) {
        for (OrderItem item : order.getItems()) {
            eventService.record(type, item.getProduct().getId(), item.getQuantity());
        }
    }

    private CustomerOrder findOrder(Long id) {

        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"));
    }

    private void checkPending(CustomerOrder order) {

        if (order.getStatus() != OrderStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only pending orders can be modified");
        }
    }

    private OrderResponse toResponse(CustomerOrder order) {

        List<OrderResponse.Item> items = order.getItems()
                .stream()
                .map(item -> new OrderResponse.Item(
                        item.getProduct().getId(),
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getUnitPrice()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getWarehouse().getId(),
                order.getCustomerName(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getCreatedAt(),
                items
        );
    }
}
