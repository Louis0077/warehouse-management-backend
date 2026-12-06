
package com.wms.warehouse.dto;

public record InventoryResponse(
        Long id,
        Long productId,
        String productName,
        Long warehouseId,
        String warehouseName,
        int quantity
) {
}
