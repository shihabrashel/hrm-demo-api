package com.example.hrm_demo_api.service;

import com.example.hrm_demo_api.dto.user.CreateUserRequest;
import com.example.hrm_demo_api.dto.user.UpdateUserRequest;
import com.example.hrm_demo_api.dto.user.UserResponse;
import com.example.hrm_demo_api.entity.Employee;
import com.example.hrm_demo_api.entity.Role;
import com.example.hrm_demo_api.entity.User;
import com.example.hrm_demo_api.exception.EmployeeNotFoundException;
import com.example.hrm_demo_api.exception.UserAccountConflictException;
import com.example.hrm_demo_api.exception.UserNotFoundException;
import com.example.hrm_demo_api.repository.EmployeeRepository;
import com.example.hrm_demo_api.repository.RoleRepository;
import com.example.hrm_demo_api.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
public class UserService {
    private final EmployeeRepository employeeRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final DataAuditLogService dataAuditLogService;
    private final ObjectMapper objectMapper;

    public UserService(EmployeeRepository employeeRepository
    , UserRepository userRepository
    ,RoleRepository roleRepository
    ,PasswordEncoder passwordEncoder
    ,DataAuditLogService dataAuditLogService
    ,ObjectMapper objectMapper){
        this.employeeRepository=employeeRepository;
        this.userRepository=userRepository;
        this.roleRepository=roleRepository;
        this.passwordEncoder=passwordEncoder;
        this.dataAuditLogService=dataAuditLogService;
        this.objectMapper=objectMapper;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {
        return userRepository.findAllEmployeeAccounts();
    }

    @Transactional(readOnly = true)
    public UserResponse getUser(Long id) {
        User user = userRepository.findById(id)
                .filter(account -> !account.isDeleted())
                .orElseThrow(() -> new UserNotFoundException(id));

        return toResponse(user, findLinkedEmployee(id));
    }
    @Transactional
    public UserResponse createUser(CreateUserRequest request, Long actorUserId) {
        var employee = employeeRepository.findByIdForUpdate(request.employeeId())
                .orElseThrow(() -> new EmployeeNotFoundException(request.employeeId()));

        if (employee.isDeleted()) {
            throw new EmployeeNotFoundException(request.employeeId());
        }

        if (!employee.isActive()) {
            throw new UserAccountConflictException("Employee is inactive.");
        }

        if (employee.getUserId() != null) {
            throw new UserAccountConflictException("Employee already has a user account.");
        }

        var username = request.username().strip();
        if (userRepository.existsByUsername(username)) {
            throw new UserAccountConflictException("Username already exists.");
        }

        var role = roleRepository.findByCodeAndActiveTrue("EMPLOYEE")
                .orElseThrow(() -> new IllegalStateException("Active EMPLOYEE role is missing."));

        var user = new User(username,request.email(), passwordEncoder.encode(request.password()), actorUserId);
        user.assignRole(role);

        var savedUser = userRepository.save(user);
        employee.linkUser(savedUser.getId(), actorUserId);

        var changes = objectMapper.createObjectNode();

        var emailChange = changes.putObject("email");
        emailChange.putNull("old");
        emailChange.put("new", savedUser.getEmail());

        var usernameChange = changes.putObject("username");
        usernameChange.putNull("old");
        usernameChange.put("new", savedUser.getUsername());

        var activeChange = changes.putObject("isActive");
        activeChange.putNull("old");
        activeChange.put("new", savedUser.isActive());

        dataAuditLogService.record(
                "USER",
                savedUser.getId(),
                "CREATED",
                objectMapper.writeValueAsString(changes),
                actorUserId
        );

        return new UserResponse(
                savedUser.getId(), employee.getId(), savedUser.getUsername(), savedUser.isActive()
        );
    }
    @Transactional
    public UserResponse updateUser(Long id, UpdateUserRequest request, Long actorUserId) {
        var user = findUserForUpdate(id);
        if (user.isDeleted()) {
            throw new UserNotFoundException(id);
        }
        boolean oldActive = user.isActive();
        var employee = findLinkedEmployee(id);

        var changes = objectMapper.createObjectNode();

        if (user.isActive() != request.isActive()) {
            user.changeActiveStatus(request.isActive(), actorUserId);

            var activeChange = changes.putObject("isActive");
            activeChange.put("old", oldActive);
            activeChange.put("new", user.isActive());
        }

        if (request.password() != null) {
            var passwordHash = passwordEncoder.encode(request.password());
            user.changePasswordHash(passwordHash, actorUserId);

            changes.put("passwordChanged", true);
        }
        if (!changes.isEmpty()) {
            dataAuditLogService.record(
                    "USER",
                    user.getId(),
                    "UPDATED",
                    objectMapper.writeValueAsString(changes),
                    actorUserId
            );
        }
        return toResponse(user, employee);
    }
    @Transactional
    public void deleteUser(Long id, Long actorUserId) {
        User user = findUserForUpdate(id);
        findLinkedEmployee(id);

        var oldDeleted=user.isDeleted();

        if (!oldDeleted) {
            user.markDeleted(actorUserId);

            var changes = objectMapper.createObjectNode();

            var deletedChange = changes.putObject("isDeleted");
            deletedChange.put("old", oldDeleted);
            deletedChange.put("new", user.isDeleted());

            dataAuditLogService.record(
                    "USER",
                    user.getId(),
                    "DELETED",
                    objectMapper.writeValueAsString(changes),
                    actorUserId
            );
        }
    }

    private User findUserForUpdate(Long id) {
        return userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    private Employee findLinkedEmployee(Long userId) {
        return employeeRepository.findByUserId(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    private UserResponse toResponse(User user, Employee employee) {
        return new UserResponse(
                user.getId(), employee.getId(), user.getUsername(), user.isActive()
        );
    }
}
