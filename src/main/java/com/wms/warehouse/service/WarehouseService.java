
package com.wms.warehouse.service;

import com.wms.warehouse.dto.WarehouseRequest;
import com.wms.warehouse.dto.WarehouseResponse;
import com.wms.warehouse.entity.Warehouse;
import com.wms.warehouse.repository.WarehouseRepository;

import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.domain.Pageable;

import java.util.List;

@Service
public class WarehouseService {

    private final WarehouseRepository warehouseRepository;

    public WarehouseService(
            WarehouseRepository warehouseRepository) {

        this.warehouseRepository = warehouseRepository;
    }

    public WarehouseResponse createWarehouse(
            WarehouseRequest request) {

        if (warehouseRepository.existsByCode(request.code())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Warehouse code already exists");
        }

        Warehouse warehouse = new Warehouse(
                request.code(),
                request.name(),
                request.location()
        );

        return toResponse(
                warehouseRepository.save(warehouse));
    }

    public List<WarehouseResponse> getAllWarehouses(Pageable page) {

        return warehouseRepository.findAll(page)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public WarehouseResponse getWarehouseById(Long id) {

        Warehouse warehouse = warehouseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Warehouse not found"));

        return toResponse(warehouse);
    }

    private WarehouseResponse toResponse(Warehouse warehouse) {

        return new WarehouseResponse(
                warehouse.getId(),
                warehouse.getCode(),
                warehouse.getName(),
                warehouse.getLocation()
        );
    }
}
