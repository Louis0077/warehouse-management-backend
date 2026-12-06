
package com.wms.warehouse.service;

import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.InventoryResponse;

import com.wms.warehouse.entity.Inventory;
import com.wms.warehouse.entity.Product;
import com.wms.warehouse.entity.Warehouse;

import com.wms.warehouse.repository.InventoryRepository;
import com.wms.warehouse.repository.ProductRepository;
import com.wms.warehouse.repository.WarehouseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository) {

        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
    }

    @Transactional
    public InventoryResponse addStock(StockRequest request) {

        Product product = productRepository
                .findById(request.productId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Product not found"));

        Warehouse warehouse = warehouseRepository
                .findById(request.warehouseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Warehouse not found"));

        Inventory inventory = inventoryRepository
                .findByProductIdAndWarehouseId(
                        request.productId(),
                        request.warehouseId())
                .orElseGet(() -> new Inventory(
                        product, warehouse, 0));

        if (request.quantity() >
                Integer.MAX_VALUE - inventory.getQuantity()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Stock quantity exceeds maximum limit");
        }

        inventory.setQuantity(
                inventory.getQuantity() + request.quantity());

        return toResponse(inventoryRepository.save(inventory));
    }

    @Transactional
    public InventoryResponse removeStock(StockRequest request) {

        Inventory inventory = inventoryRepository
                .findByProductIdAndWarehouseId(
                        request.productId(),
                        request.warehouseId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Inventory not found"));

        if (inventory.getQuantity() < request.quantity()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Insufficient stock");
        }

        inventory.setQuantity(
                inventory.getQuantity() - request.quantity());

        return toResponse(inventoryRepository.save(inventory));
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventory() {

        return inventoryRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getByWarehouse(Long id) {

        return inventoryRepository.findByWarehouseId(id)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getByProduct(Long id) {

        return inventoryRepository.findByProductId(id)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private InventoryResponse toResponse(Inventory inventory) {

        return new InventoryResponse(
                inventory.getId(),
                inventory.getProduct().getId(),
                inventory.getProduct().getName(),
                inventory.getWarehouse().getId(),
                inventory.getWarehouse().getName(),
                inventory.getQuantity()
        );
    }
}
