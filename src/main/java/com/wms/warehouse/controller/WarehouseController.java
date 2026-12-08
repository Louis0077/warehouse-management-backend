
package com.wms.warehouse.controller;

import com.wms.warehouse.dto.WarehouseRequest;
import com.wms.warehouse.dto.WarehouseResponse;
import com.wms.warehouse.service.WarehouseService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import java.util.List;

@RestController
@RequestMapping("/api/v1/warehouses")
public class WarehouseController {

    private final WarehouseService warehouseService;

    public WarehouseController(
            WarehouseService warehouseService) {

        this.warehouseService = warehouseService;
    }

    @PostMapping
    public ResponseEntity<WarehouseResponse> createWarehouse(
            @Valid @RequestBody WarehouseRequest request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(warehouseService.createWarehouse(request));
    }

    @GetMapping
    public List<WarehouseResponse> getAllWarehouses(@PageableDefault(sort = "id") Pageable page) {

        return warehouseService.getAllWarehouses(page);
    }

    @GetMapping("/{id}")
    public WarehouseResponse getWarehouseById(
            @PathVariable Long id) {

        return warehouseService.getWarehouseById(id);
    }
}
