package com.wms.warehouse;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

@TestConfiguration(proxyBeanMethods = false)
class PostgresTestConfiguration {

    static final String ADMIN_PASSWORD = UUID.randomUUID().toString();
    static final String STAFF_PASSWORD = UUID.randomUUID().toString();
    static final String READER_PASSWORD = UUID.randomUUID().toString();

    @Bean
    DynamicPropertyRegistrar testPasswords() {
        return properties -> {
            properties.add("WAREHOUSE_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
            properties.add("WAREHOUSE_STAFF_PASSWORD", () -> STAFF_PASSWORD);
            properties.add("WAREHOUSE_READER_PASSWORD", () -> READER_PASSWORD);
        };
    }

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:17");
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
        return new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    }
}
