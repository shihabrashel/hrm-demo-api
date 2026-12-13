package com.example.hrm_demo_api.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class RequestLogContextConfig implements WebMvcConfigurer {

    public static final String USER_ID_ATTRIBUTE =
            RequestLogContextConfig.class.getName() + ".userId";

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    Object handler
            ) {
                var authentication = SecurityContextHolder.getContext().getAuthentication();

                if (authentication instanceof JwtAuthenticationToken jwt
                        && jwt.isAuthenticated()) {
                    try {
                        var userId = Long.valueOf(jwt.getToken().getSubject());
                        request.setAttribute(USER_ID_ATTRIBUTE, userId);
                    } catch (NumberFormatException exception) {
                        // An unexpected subject format should not break request logging.
                    }
                }

                return true;
            }
        }).addPathPatterns("/api/**");
    }
}