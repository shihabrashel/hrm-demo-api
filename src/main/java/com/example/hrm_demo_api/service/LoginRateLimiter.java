package com.example.hrm_demo_api.service;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

import io.github.bucket4j.BucketConfiguration;
import io.github.bucket4j.distributed.proxy.ProxyManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Service;

@Service
public class LoginRateLimiter {

    private final ProxyManager<String> buckets;
    private final BucketConfiguration configuration;

    public LoginRateLimiter(
            ProxyManager<String> buckets,
            @Value("${app.rate-limit.login.max-requests}") int maxRequests,
            @Value("${app.rate-limit.login.window}") String window
    ) {
        this.buckets = buckets;
        Duration refillPeriod = DurationStyle.detectAndParse(window);

        this.configuration = BucketConfiguration.builder()
                .addLimit(limit -> limit
                        .capacity(maxRequests)
                        .refillIntervally(maxRequests, refillPeriod))
                .build();
    }

    public long retryAfterSeconds(String clientIp) {
        var bucket = buckets.getProxy(
                "hrm-demo:bucket4j:login:" + clientIp,
                () -> configuration
        );
        var probe = bucket.tryConsumeAndReturnRemaining(1);

        if (probe.isConsumed()) {
            return 0;
        }

        long waitNanos = probe.getNanosToWaitForRefill();
        return Math.max(1L, Math.ceilDiv(waitNanos, TimeUnit.SECONDS.toNanos(1)));
    }
}