
package com.wms.warehouse.dto;

import com.wms.warehouse.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        Long warehouseId,
        String customerName,
        OrderStatus status,
        BigDecimal totalAmount,
        Instant createdAt,
        List<Item> items
) {

    public record Item(
            Long productId,
            String productName,
            int quantity,
            BigDecimal unitPrice
    ) {
    }
}
