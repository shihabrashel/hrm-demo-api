package com.example.hrm_demo_api.dto.transport;

public record TransportContext(String id
        , String method
        , String route
        , byte[] key
        , boolean body
        , boolean query) {
}
