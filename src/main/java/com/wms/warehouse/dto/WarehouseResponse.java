
package com.wms.warehouse.dto;

public record WarehouseResponse(
        Long id,
        String code,
        String name,
        String location
) {
}
