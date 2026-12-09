package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.user.CreateUserRequest;
import com.example.hrm_demo_api.dto.user.UserResponse;
import com.example.hrm_demo_api.service.UserService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RolesAllowed("HR_ADMIN")
@RequestMapping("${app.api.base-path}/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService){
        this.userService=userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createUser(
            @Valid @RequestBody CreateUserRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return userService.createUser(request, Long.valueOf(jwt.getSubject()));
    }
}
