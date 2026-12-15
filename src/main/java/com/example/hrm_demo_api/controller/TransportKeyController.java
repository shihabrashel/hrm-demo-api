package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.service.TransportCrypto;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.Map;

@RestController
public class TransportKeyController {

    private final TransportCrypto crypto;

    public TransportKeyController(TransportCrypto crypto)
    {
        this.crypto = crypto;
    }

    @GetMapping("${app.api.base-path}/transport/key")
    public ResponseEntity<Map<String, Object>> key() throws Exception {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(crypto.publicKey());
    }
}
