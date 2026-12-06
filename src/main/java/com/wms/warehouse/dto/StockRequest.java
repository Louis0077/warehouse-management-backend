
package com.wms.warehouse.dto;

import jakarta.validation.constraints.*;

public record StockRequest(

        @NotNull
        @Positive
        Long productId,

        @NotNull
        @Positive
        Long warehouseId,

        @NotNull
        @Positive
        Integer quantity

) {
}
