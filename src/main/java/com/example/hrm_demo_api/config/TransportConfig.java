package com.example.hrm_demo_api.config;

import com.example.hrm_demo_api.filter.EncryptedTransportFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TransportConfig {
    @Bean
    public FilterRegistrationBean<EncryptedTransportFilter> transportFilterRegistration(EncryptedTransportFilter filter) {
        var registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false); // Installed once inside Spring Security, after CORS and before authentication.
        return registration;
    }
}
