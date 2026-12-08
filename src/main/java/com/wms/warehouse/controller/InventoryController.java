
package com.wms.warehouse.controller;

import com.wms.warehouse.dto.StockRequest;
import com.wms.warehouse.dto.InventoryResponse;
import com.wms.warehouse.service.InventoryService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(
            InventoryService inventoryService) {

        this.inventoryService = inventoryService;
    }

    @PostMapping("/add")
    public InventoryResponse addStock(
            @Valid @RequestBody StockRequest request) {

        return inventoryService.addStock(request);
    }

    @PostMapping("/remove")
    public InventoryResponse removeStock(
            @Valid @RequestBody StockRequest request) {

        return inventoryService.removeStock(request);
    }

    @GetMapping
    public List<InventoryResponse> getAllInventory(@PageableDefault(sort = "id") Pageable page) {

        return inventoryService.getAllInventory(page);
    }

    @GetMapping("/warehouse/{id}")
    public List<InventoryResponse> getByWarehouse(
            @PathVariable Long id, @PageableDefault(sort = "id") Pageable page) {

        return inventoryService.getByWarehouse(id, page);
    }

    @GetMapping("/product/{id}")
    public List<InventoryResponse> getByProduct(
            @PathVariable Long id, @PageableDefault(sort = "id") Pageable page) {

        return inventoryService.getByProduct(id, page);
    }
}
