package com.example.hrm_demo_api.service;

import com.example.hrm_demo_api.dto.login.LoginRequest;
import com.example.hrm_demo_api.dto.login.LoginUser;
import com.example.hrm_demo_api.entity.Role;
import com.example.hrm_demo_api.repository.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository
    ,PasswordEncoder passwordEncoder){
        this.userRepository=userRepository;
        this.passwordEncoder=passwordEncoder;
    }

    @Transactional(readOnly = true)
    public LoginUser verifyCredentials(LoginRequest request){
        if (request.userName() == null || request.userName().isBlank()
                || request.password() == null || request.password().isEmpty()) {
            throw new BadCredentialsException("Invalid username or password");
        }

        var user = userRepository.findByUsername(request.userName())
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));

        var passwordMatches =
                passwordEncoder.matches(request.password(), user.getPasswordHash());

        if (!passwordMatches || !user.isActive()) {
            throw new BadCredentialsException("Invalid username or password");
        }

        var roles = user.getRoles().stream()
                .filter(Role::isActive)
                .map(Role::getCode)
                .sorted()
                .toList();
        return new LoginUser(user.getId(), user.getUsername(), roles);
    }
}
