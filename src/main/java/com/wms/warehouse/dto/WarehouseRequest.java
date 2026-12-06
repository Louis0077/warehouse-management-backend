
package com.wms.warehouse.dto;

import jakarta.validation.constraints.*;

public record WarehouseRequest(

        @NotBlank
        @Size(max = 50)
        String code,

        @NotBlank
        @Size(max = 150)
        String name,

        @NotBlank
        @Size(max = 255)
        String location

) {
}
