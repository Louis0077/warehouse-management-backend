package com.wms.warehouse;

import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.WarehouseRequest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresTestConfiguration.class)
class SecurityRolesTest {

    @LocalServerPort
    private int port;

    @Test
    void wrongPasswordReturnsUnauthorized() {
        int status = api("reader", "incorrect-test-password").get().uri("/inventory")
                .exchange((request, response) -> response.getStatusCode().value());

        assertEquals(401, status);
    }

    @Test
    void readerCanViewStockButCannotRemoveIt() {
        RestClient reader = api("reader", PostgresTestConfiguration.READER_PASSWORD);
        int readStatus = reader.get().uri("/inventory")
                .exchange((request, response) -> response.getStatusCode().value());
        int writeStatus = reader.post().uri("/inventory/remove")
                .body(new StockRequest(1L, 1L, 1))
                .exchange((request, response) -> response.getStatusCode().value());

        assertEquals(200, readStatus);
        assertEquals(403, writeStatus);
    }

    @Test
    void staffCanCreateWarehouseButCannotCreateProduct() {
        RestClient staff = api("staff", PostgresTestConfiguration.STAFF_PASSWORD);
        int warehouseStatus = staff.post().uri("/warehouses")
                .body(new WarehouseRequest("SECURITY-TEST", "Test warehouse", "Local"))
                .exchange((request, response) -> response.getStatusCode().value());
        int productStatus = staff.post().uri("/products")
                .body(new ProductRequest("SECURITY-TEST", "Test product", null, BigDecimal.ONE))
                .exchange((request, response) -> response.getStatusCode().value());

        assertEquals(201, warehouseStatus);
        assertEquals(403, productStatus);
    }

    @Test
    void browserWriteRequiresCsrfTokenEvenWithAdminCredentials() {
        int status = api("admin", PostgresTestConfiguration.ADMIN_PASSWORD)
                .post().uri("/products")
                .header("Origin", "http://localhost:" + port)
                .body(new ProductRequest("CSRF-TEST", "Test product", null, BigDecimal.ONE))
                .exchange((request, response) -> response.getStatusCode().value());

        assertEquals(403, status);
    }

    private RestClient api(String username, String password) {
        return RestClient.builder()
                .baseUrl("http://localhost:" + port + "/api/v1")
                .defaultHeaders(headers -> headers.setBasicAuth(username, password))
                .build();
    }
}
