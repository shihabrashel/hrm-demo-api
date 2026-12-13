package com.example.hrm_demo_api.config;

import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
public class ApplicationLogConfig {

    @Bean(defaultCandidate = false)
    public ThreadPoolTaskExecutor applicationLogExecutor() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("application-log-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(5);
        executor.setRejectedExecutionHandler((task, pool) ->
                LoggerFactory.getLogger(ApplicationLogConfig.class)
                        .warn("Application log database queue unavailable")
        );
        return executor;
    }
}