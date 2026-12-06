
package com.wms.warehouse.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record OrderRequest(

        @NotNull
        @Positive
        Long warehouseId,

        @NotBlank
        @Size(max = 255)
        String customerName,

        @NotEmpty
        @Size(max = 100)
        List<@NotNull @Valid Item> items

) {

    public record Item(

            @NotNull
            @Positive
            Long productId,

            @NotNull
            @Positive
            Integer quantity

    ) {
    }
}
