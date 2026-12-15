package com.example.hrm_demo_api.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import java.time.Duration;

@Service
public class TransportReplayGuard {
    private final StringRedisTemplate redis;
    public TransportReplayGuard(StringRedisTemplate redis) { this.redis = redis; }
    public boolean claim(String id) {
        // Shared across instances. Fail closed if replay storage is unavailable.
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent("hrm:transport:request:" + id, "1", Duration.ofSeconds(180)));
    }
}
