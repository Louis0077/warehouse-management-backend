
package com.wms.warehouse.mapper;

import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.ProductResponse;
import com.wms.warehouse.entity.Product;

import org.springframework.stereotype.Component;

@Component
public class ProductMapper {

    public Product toEntity(ProductRequest request) {

        return new Product(
                null,
                request.sku(),
                request.name(),
                request.description(),
                request.price()
        );
    }

    public ProductResponse toResponse(Product product) {

        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getDescription(),
                product.getPrice()
        );
    }
}
