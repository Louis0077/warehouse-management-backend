package com.wms.warehouse.controller;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class CsrfController {

    @GetMapping("/api/v1/csrf")
    CsrfToken token(CsrfToken token) {
        return token;
    }
}
