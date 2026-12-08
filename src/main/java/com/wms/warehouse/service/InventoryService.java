
package com.wms.warehouse.service;

import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.InventoryResponse;

import com.wms.warehouse.entity.Inventory;
import com.wms.warehouse.entity.Product;
import com.wms.warehouse.entity.Warehouse;

import com.wms.warehouse.exception.InsufficientStockException;
import com.wms.warehouse.repository.InventoryRepository;
import com.wms.warehouse.repository.ProductRepository;
import com.wms.warehouse.repository.WarehouseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final EventService eventService;

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            EventService eventService) {

        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.eventService = eventService;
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

        Inventory saved = inventoryRepository.save(inventory);
        eventService.record("STOCK_ADDED", request.productId(), request.quantity());
        return toResponse(saved);
    }

    @Transactional
    public InventoryResponse removeStock(StockRequest request) {
        int updatedRows = inventoryRepository.decrementIfAvailable(
                request.productId(), request.warehouseId(), request.quantity());

        if (updatedRows == 0) {
            throw new InsufficientStockException();
        }

        eventService.record("STOCK_REMOVED", request.productId(), request.quantity());
        return inventoryRepository.readStock(request.productId(), request.warehouseId());
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getAllInventory(Pageable page) {

        return inventoryRepository.findAll(page)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getByWarehouse(Long id, Pageable page) {

        return inventoryRepository.findByWarehouseId(id, page)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> getByProduct(Long id, Pageable page) {

        return inventoryRepository.findByProductId(id, page)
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
