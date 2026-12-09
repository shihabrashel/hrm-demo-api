package com.example.hrm_demo_api.dto.menu;

import java.util.List;

public record MenuResponse(
        Long id,
        String code,
        String name,
        String navigateUrl,
        String icon,
        int sortOrder,
        List<MenuResponse> children
) {
}