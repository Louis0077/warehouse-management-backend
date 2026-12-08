
package com.wms.warehouse.service;

import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.ProductResponse;
import com.wms.warehouse.entity.Product;
import com.wms.warehouse.exception.ProductNotFoundException;
import com.wms.warehouse.mapper.ProductMapper;
import com.wms.warehouse.repository.InventoryRepository;
import com.wms.warehouse.repository.ProductRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.stereotype.Service;

import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final InventoryRepository inventoryRepository;

    public ProductService(
            ProductRepository productRepository,
            ProductMapper productMapper,
            InventoryRepository inventoryRepository) {

        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.inventoryRepository = inventoryRepository;
    }

    // Create product
    @CacheEvict(value = "products", allEntries = true)
    public ProductResponse createProduct(ProductRequest request) {

        if (productRepository.existsBySku(request.sku())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU already exists");
        }

        Product product = productMapper.toEntity(request);

        Product savedProduct = productRepository.save(product);

        return productMapper.toResponse(savedProduct);
    }

    // Retrieve all products
    @Cacheable(value = "products", key = "#p0.toString()")
    public List<ProductResponse> getAllProducts(Pageable page) {

        return productRepository.findAll(page)
                .stream()
                .map(productMapper::toResponse)
                .toList();
    }

    // Retrieve product by ID
    public ProductResponse getProductById(Long id) {

        Product product = findProductOrThrow(id);

        return productMapper.toResponse(product);
    }

    // Update product
    @CacheEvict(value = "products", allEntries = true)
    public ProductResponse updateProduct(
            Long id, ProductRequest request) {

        Product existingProduct = findProductOrThrow(id);

        if (productRepository.existsBySkuAndIdNot(request.sku(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU already exists");
        }

        existingProduct.setSku(request.sku());
        existingProduct.setName(request.name());
        existingProduct.setDescription(request.description());
        existingProduct.setPrice(request.price());

        Product updatedProduct =
                productRepository.save(existingProduct);

        return productMapper.toResponse(updatedProduct);
    }

    // Delete product
    @CacheEvict(value = "products", allEntries = true)
    public void deleteProduct(Long id) {

        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }

        if (inventoryRepository.existsByProductIdAndQuantityGreaterThan(id, 0)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Product still has stock");
        }

        productRepository.deleteById(id);
    }

    // Internal helper method
    private Product findProductOrThrow(Long id) {

        return productRepository.findById(id)
                .orElseThrow(() ->
                        new ProductNotFoundException(id));
    }
}
