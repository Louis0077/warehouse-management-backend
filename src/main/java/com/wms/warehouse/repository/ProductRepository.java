
package com.wms.warehouse.repository;

import com.wms.warehouse.entity.Product;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

@Repository
public class ProductRepository {

    private final Map<Long, Product> products = new HashMap<>();

    private final AtomicLong idGenerator = new AtomicLong(1);

    // Create or update a product
    public Product save(Product product) {

        if (product.getId() == null) {
            product.setId(idGenerator.getAndIncrement());
        }

        products.put(product.getId(), product);

        return product;
    }

    // Retrieve all products
    public List<Product> findAll() {
        return new ArrayList<>(products.values());
    }

    // Retrieve a product by ID
    public Optional<Product> findById(Long id) {
        return Optional.ofNullable(products.get(id));
    }

    // Check if a product exists
    public boolean existsById(Long id) {
        return products.containsKey(id);
    }

    // Delete a product
    public void deleteById(Long id) {
        products.remove(id);
    }
}
