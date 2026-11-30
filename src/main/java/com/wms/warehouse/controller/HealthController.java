package com.wms.warehouse.controller;

import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;


@RestController 
public class HealthController {
    
    @GetMapping("/api/v1/health")
    public String health() {
        return "Warehouse Management API is running";
    }
    
}
