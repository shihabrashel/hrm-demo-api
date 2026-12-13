package com.example.hrm_demo_api.dto.log;

import java.util.List;

public record LogPage<T>(List<T> items, Long nextBeforeId) {
}