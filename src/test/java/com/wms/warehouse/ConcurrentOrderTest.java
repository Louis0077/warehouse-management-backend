package com.wms.warehouse;

import com.wms.warehouse.dto.OrderRequest;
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
        RestClient api = RestClient.builder()
                .baseUrl("http://localhost:" + port + "/api/v1")
                .defaultHeaders(headers -> headers.setBasicAuth("admin", PostgresTestConfiguration.ADMIN_PASSWORD))
                .build();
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

        OrderRequest order = new OrderRequest(warehouse.id(), "Test customer",
                List.of(new OrderRequest.Item(product.id(), 1)));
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
                    return api.post().uri("/orders").body(order)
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
}
