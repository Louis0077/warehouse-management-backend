package com.wms.warehouse.dto;

import java.time.Instant;

public record EventResponse(
        Long id,
        String type,
        Long productId,
        int quantity,
        String username,
        Instant createdAt) {
}
