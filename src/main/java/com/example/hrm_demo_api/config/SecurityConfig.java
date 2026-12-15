package com.example.hrm_demo_api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.config.Customizer;
import com.example.hrm_demo_api.filter.EncryptedTransportFilter;
import org.springframework.web.filter.CorsFilter;


@Configuration
@EnableMethodSecurity(jsr250Enabled = true)
public class SecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity httpSecurity,
                                                   @Value("${app.api.auth-path}") String authPath,
                                                   @Value("${app.api.base-path}") String apiBasePath,
                                                   EncryptedTransportFilter transportFilter){

        var paths = PathPatternRequestMatcher.withDefaults();

        var login = paths.matcher(HttpMethod.POST, authPath + "/login");
        var verifyOtp=paths.matcher(HttpMethod.POST, authPath + "/verify-otp");
        var refresh = paths.matcher(HttpMethod.POST, authPath + "/refresh");
        var logout = paths.matcher(HttpMethod.POST, authPath + "/logout");
        var transportKey=paths.matcher(HttpMethod.GET, apiBasePath + "/transport/key");

        var roleConverter = new JwtGrantedAuthoritiesConverter();
        roleConverter.setAuthoritiesClaimName("roles");
        roleConverter.setAuthorityPrefix("ROLE_");

        var jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(roleConverter);

        return httpSecurity
                .cors(Customizer.withDefaults())
                .addFilterAfter(transportFilter, CorsFilter.class)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(login, refresh, logout,verifyOtp,transportKey).permitAll()
                        .anyRequest().authenticated())
                .csrf(csrf -> csrf.ignoringRequestMatchers(
                        login
                        , verifyOtp
                        , refresh
                        , logout))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
                .build();
    }
}
