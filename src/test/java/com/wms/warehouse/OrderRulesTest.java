package com.wms.warehouse;

import com.wms.warehouse.dto.EventResponse;
import com.wms.warehouse.dto.OrderRequest;
import com.wms.warehouse.dto.OrderResponse;
import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.WarehouseRequest;
import com.wms.warehouse.entity.OrderStatus;
import com.wms.warehouse.exception.InsufficientStockException;
import com.wms.warehouse.service.EventService;
import com.wms.warehouse.job.LowStockJob;
import com.wms.warehouse.service.InventoryService;
import com.wms.warehouse.service.OrderService;
import com.wms.warehouse.service.ProductService;
import com.wms.warehouse.service.WarehouseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@Import(PostgresTestConfiguration.class)
class OrderRulesTest {

    @Autowired
    private OrderService orders;

    @Autowired
    private InventoryService inventory;

    @Autowired
    private ProductService products;

    @Autowired
    private WarehouseService warehouses;

    @Autowired
    private EventService events;

    @Autowired
    private LowStockJob lowStockJob;

    private Long productId;
    private Long warehouseId;

    @BeforeEach
    void putTenUnitsInStock() {
        String code = UUID.randomUUID().toString();
        productId = products.createProduct(new ProductRequest(code, "Test product", null, BigDecimal.ONE)).id();
        warehouseId = warehouses.createWarehouse(new WarehouseRequest(code, "Test warehouse", "Test location")).id();
        inventory.addStock(new StockRequest(productId, warehouseId, 10));
    }

    @Test
    void createTakesStock() {
        OrderResponse order = orderThreeUnits();

        assertEquals(List.of("ORDER_PLACED", "STOCK_REMOVED", "STOCK_ADDED"), eventTypes());
        assertEquals(OrderStatus.PENDING, order.status());
        assertEquals(7, stock());
    }

    @Test
    void cancelGivesStockBack() {
        OrderResponse order = orderThreeUnits();

        OrderResponse cancelled = orders.cancelOrder(order.id());

        assertEquals(List.of("ORDER_CANCELLED", "STOCK_ADDED", "ORDER_PLACED", "STOCK_REMOVED", "STOCK_ADDED"),
                eventTypes());
        assertEquals(OrderStatus.CANCELLED, cancelled.status());
        assertEquals(10, stock());
    }

    @Test
    void completedOrderCannotBeCancelled() {
        OrderResponse order = orderThreeUnits();

        OrderResponse completed = orders.completeOrder(order.id());
        ResponseStatusException conflict = assertThrows(
                ResponseStatusException.class, () -> orders.cancelOrder(order.id()));

        assertEquals(List.of("ORDER_COMPLETED", "ORDER_PLACED", "STOCK_REMOVED", "STOCK_ADDED"), eventTypes());
        assertEquals(OrderStatus.COMPLETED, completed.status());
        assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
        assertEquals(7, stock());
    }

    @Test
    void failedOrderRollsBackStockAndEvents() {
        OrderRequest request = new OrderRequest(warehouseId, "Test customer", List.of(
                new OrderRequest.Item(productId, 3),
                new OrderRequest.Item(productId, 8)));

        assertThrows(InsufficientStockException.class, () -> orders.createOrder(request));

        assertEquals(10, stock());
        assertEquals(List.of("STOCK_ADDED"), eventTypes());
    }

    @Test
    void jobAlertsBelowThresholdOncePerRemoval() {
        inventory.removeStock(new StockRequest(productId, warehouseId, 5));
        lowStockJob.checkLowStock();
        assertEquals(List.of("STOCK_REMOVED", "STOCK_ADDED"), eventTypes());

        inventory.removeStock(new StockRequest(productId, warehouseId, 1));
        lowStockJob.checkLowStock();
        lowStockJob.checkLowStock();

        List<EventResponse> alerts = events.newest(productId, PageRequest.of(0, 10)).stream()
                .filter(event -> event.type().equals("LOW_STOCK"))
                .toList();
        assertEquals(1, alerts.size());
        assertEquals(4, alerts.getFirst().quantity());
    }

    private List<String> eventTypes() {
        return events.newest(productId, PageRequest.of(0, 10)).stream()
                .map(EventResponse::type)
                .toList();
    }

    private OrderResponse orderThreeUnits() {
        return orders.createOrder(new OrderRequest(
                warehouseId, "Test customer", List.of(new OrderRequest.Item(productId, 3))));
    }

    private int stock() {
        return inventory.getByProduct(productId, PageRequest.of(0, 1)).getFirst().quantity();
    }
}
