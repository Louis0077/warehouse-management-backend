package com.wms.warehouse;

import com.wms.warehouse.dto.InventoryResponse;
import com.wms.warehouse.dto.OrderRequest;
import com.wms.warehouse.dto.OrderResponse;
import com.wms.warehouse.exception.ErrorResponse;
import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.ProductResponse;
import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.WarehouseRequest;
import com.wms.warehouse.dto.WarehouseResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class ConcurrentOrderTest {

    @LocalServerPort
    private int port;

    @Test
    void concurrentOrdersReserveOnlyTheAvailableStock() throws Exception {
        RestClient api = api();
        OrderRequest order = prepareOrder(api);
        int orderCount = 20;
        CountDownLatch ready = new CountDownLatch(orderCount);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> responses = new ArrayList<>();
        Map<Integer, Integer> statusCounts = new TreeMap<>();

        try (var workers = Executors.newFixedThreadPool(orderCount)) {
            for (int i = 0; i < orderCount; i++) {
                responses.add(workers.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("Start signal did not arrive");
                    }
                    return api.post().uri("/orders")
                            .header("Idempotency-Key", UUID.randomUUID().toString())
                            .body(order)
                            .exchange((request, response) -> {
                                int status = response.getStatusCode().value();
                                if (status == 409) {
                                    ErrorResponse error = response.bodyTo(ErrorResponse.class);
                                    assertNotNull(error);
                                    assertEquals("Insufficient stock", error.message());
                                }
                                return status;
                            });
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS), "Workers did not reach the starting line");
            start.countDown();

            for (Future<Integer> response : responses) {
                statusCounts.merge(response.get(30, TimeUnit.SECONDS), 1, Integer::sum);
            }
        }

        System.out.println("Concurrent order HTTP status counts: " + statusCounts);
        assertEquals(Map.of(201, 10, 409, 10), statusCounts);
    }

    @Test
    void sameRequestKeyCreatesOnlyOneOrder() {
        RestClient api = api();
        OrderRequest order = prepareOrder(api);
        String key = UUID.randomUUID().toString();

        assertEquals(201, submit(api, order, key));
        assertEquals(409, submit(api, order, key));
        OrderResponse[] orders = api.get().uri("/orders?size=100").retrieve().body(OrderResponse[].class);
        assertNotNull(orders);
        assertEquals(1, Arrays.stream(orders)
                .filter(saved -> saved.warehouseId().equals(order.warehouseId()))
                .count());
        Long productId = order.items().getFirst().productId();
        InventoryResponse[] inventory = api.get().uri("/inventory/product/{id}", productId)
                .retrieve().body(InventoryResponse[].class);
        assertNotNull(inventory);
        assertEquals(9, inventory[0].quantity());
    }

    @Test
    void rejectedOrderReleasesItsRequestKey() {
        RestClient api = api();
        OrderRequest order = prepareOrder(api);
        String key = UUID.randomUUID().toString();
        Long productId = order.items().getFirst().productId();
        OrderRequest oversized = new OrderRequest(order.warehouseId(), order.customerName(),
                List.of(new OrderRequest.Item(productId, 11)));

        assertEquals(409, submit(api, oversized, key));
        assertEquals(201, submit(api, order, key));
    }

    private int submit(RestClient api, OrderRequest order, String key) {
        return api.post().uri("/orders")
                .header("Idempotency-Key", key)
                .body(order)
                .exchange((request, response) -> response.getStatusCode().value());
    }

    private RestClient api() {
        return RestClient.builder()
                .baseUrl("http://localhost:" + port + "/api/v1")
                .defaultHeaders(headers -> headers.setBasicAuth("admin", PostgresTestConfiguration.ADMIN_PASSWORD))
                .build();
    }

    private OrderRequest prepareOrder(RestClient api) {
        String uniqueCode = UUID.randomUUID().toString();

        ProductResponse product = api.post().uri("/products")
                .body(new ProductRequest(uniqueCode, "Test product", "Concurrency test", BigDecimal.ONE))
                .retrieve().body(ProductResponse.class);
        WarehouseResponse warehouse = api.post().uri("/warehouses")
                .body(new WarehouseRequest(uniqueCode, "Test warehouse", "Test location"))
                .retrieve().body(WarehouseResponse.class);
        assertNotNull(product);
        assertNotNull(warehouse);

        api.post().uri("/inventory/add")
                .body(new StockRequest(product.id(), warehouse.id(), 10))
                .retrieve().toBodilessEntity();

        return new OrderRequest(warehouse.id(), "Test customer",
                List.of(new OrderRequest.Item(product.id(), 1)));
    }
}
