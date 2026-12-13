package com.example.hrm_demo_api.controller;

import com.example.hrm_demo_api.dto.employee.CreateEmployeeRequest;
import com.example.hrm_demo_api.dto.employee.EmployeeResponse;
import com.example.hrm_demo_api.dto.employee.UpdateEmployeeRequest;
import com.example.hrm_demo_api.service.EmployeeService;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Role;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RolesAllowed("HR_ADMIN")
@RequestMapping("${app.api.base-path}/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeResponse createEmployee(
            @Valid @RequestBody CreateEmployeeRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        var actorUserId = Long.valueOf(jwt.getSubject());
        return employeeService.createEmployee(request, actorUserId);
    }
    @GetMapping
    public List<EmployeeResponse> getAllEmployees() {
        return employeeService.getAllEmployees();
    }
    @GetMapping("/{id}")
    public EmployeeResponse getEmployee(@PathVariable("id") Long id) {
        return employeeService.getEmployee(id);
    }

    @PutMapping("/{id}")
    public EmployeeResponse updateEmployee(
            @PathVariable("id") Long id,
            @Valid @RequestBody UpdateEmployeeRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return employeeService.updateEmployee(id, request, Long.valueOf(jwt.getSubject()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteEmployee(
            @PathVariable("id") Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        employeeService.deleteEmployee(id, Long.valueOf(jwt.getSubject()));
    }
}