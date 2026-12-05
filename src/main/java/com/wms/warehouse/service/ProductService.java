
package com.wms.warehouse.service;

import com.wms.warehouse.dto.ProductRequest;
import com.wms.warehouse.dto.ProductResponse;
import com.wms.warehouse.entity.Product;
import com.wms.warehouse.exception.ProductNotFoundException;
import com.wms.warehouse.mapper.ProductMapper;
import com.wms.warehouse.repository.ProductRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;

    public ProductService(
            ProductRepository productRepository,
            ProductMapper productMapper) {

        this.productRepository = productRepository;
        this.productMapper = productMapper;
    }

    // Create product
    public ProductResponse createProduct(ProductRequest request) {

        Product product = productMapper.toEntity(request);

        Product savedProduct = productRepository.save(product);

        return productMapper.toResponse(savedProduct);
    }

    // Retrieve all products
    public List<ProductResponse> getAllProducts() {

        return productRepository.findAll()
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
    public ProductResponse updateProduct(
            Long id, ProductRequest request) {

        Product existingProduct = findProductOrThrow(id);

        existingProduct.setSku(request.sku());
        existingProduct.setName(request.name());
        existingProduct.setDescription(request.description());
        existingProduct.setPrice(request.price());

        Product updatedProduct =
                productRepository.save(existingProduct);

        return productMapper.toResponse(updatedProduct);
    }

    // Delete product
    public void deleteProduct(Long id) {

        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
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
