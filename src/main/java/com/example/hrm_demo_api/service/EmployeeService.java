package com.example.hrm_demo_api.service;

import java.util.List;

import com.example.hrm_demo_api.dto.employee.CreateEmployeeRequest;
import com.example.hrm_demo_api.dto.employee.EmployeeResponse;
import com.example.hrm_demo_api.dto.employee.UpdateEmployeeRequest;
import com.example.hrm_demo_api.entity.Employee;
import com.example.hrm_demo_api.exception.DuplicateEmployeeCodeException;
import com.example.hrm_demo_api.exception.EmployeeNotFoundException;
import com.example.hrm_demo_api.repository.EmployeeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.Objects;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DataAuditLogService dataAuditLogService;
    private final ObjectMapper objectMapper;

    public EmployeeService(EmployeeRepository employeeRepository
    ,DataAuditLogService dataAuditLogService
    ,ObjectMapper objectMapper) {
        this.employeeRepository = employeeRepository;
        this.dataAuditLogService=dataAuditLogService;
        this.objectMapper=objectMapper;
    }

    @Transactional
    public EmployeeResponse createEmployee(
            CreateEmployeeRequest request,
            Long actorUserId
    ) {
        String employeeCode = request.employeeCode().strip();

        if (employeeRepository.existsByEmployeeCode(employeeCode)) {
            throw new DuplicateEmployeeCodeException();
        }

        Employee employee = new Employee(
                employeeCode,
                request.fullName().strip(),
                actorUserId
        );

        var savedEmployee=employeeRepository.save(employee);

        var changes = objectMapper.createObjectNode();

        var employeeCodeChange = changes.putObject("employeeCode");
        employeeCodeChange.putNull("old");
        employeeCodeChange.put("new", savedEmployee.getEmployeeCode());

        var fullNameChange = changes.putObject("fullName");
        fullNameChange.putNull("old");
        fullNameChange.put("new", savedEmployee.getFullName());

        var activeChange = changes.putObject("isActive");
        activeChange.putNull("old");
        activeChange.put("new", savedEmployee.isActive());

        dataAuditLogService.record(
                "EMPLOYEE",
                savedEmployee.getId(),
                "CREATED",
                objectMapper.writeValueAsString(changes),
                actorUserId
        );

        return toResponse(savedEmployee);
    }

    @Transactional(readOnly = true)
    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAllByDeletedFalseOrderByEmployeeCodeAsc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployee(Long id) {
        return employeeRepository.findByIdAndDeletedFalse(id)
                .map(this::toResponse)
                .orElseThrow(() -> new EmployeeNotFoundException(id));
    }

    @Transactional
    public EmployeeResponse updateEmployee(
            Long id,
            UpdateEmployeeRequest request,
            Long actorUserId
    ) {
        Employee employee = findEmployeeForUpdate(id);

        if (employee.isDeleted()) {
            throw new EmployeeNotFoundException(id);
        }

        String employeeCode = request.employeeCode().strip();

        if (employeeRepository.existsByEmployeeCodeAndIdNot(employeeCode, id)) {
            throw new DuplicateEmployeeCodeException();
        }
        var oldEmployeeCode=employee.getEmployeeCode();
        var oldFullName = employee.getFullName();
        var oldActive = employee.isActive();

        employee.updateDetails(
                employeeCode,
                request.fullName().strip(),
                request.isActive(),
                actorUserId
        );

        var changes = objectMapper.createObjectNode();

        if (!Objects.equals(oldEmployeeCode, employee.getEmployeeCode())) {
            var change = changes.putObject("employeeCode");
            change.put("old", oldEmployeeCode);
            change.put("new", employee.getEmployeeCode());
        }

        if (!Objects.equals(oldFullName, employee.getFullName())) {
            var change = changes.putObject("fullName");
            change.put("old", oldFullName);
            change.put("new", employee.getFullName());
        }

        if (oldActive != employee.isActive()) {
            var change = changes.putObject("isActive");
            change.put("old", oldActive);
            change.put("new", employee.isActive());
        }

        if (!changes.isEmpty()) {
            dataAuditLogService.record(
                    "EMPLOYEE",
                    employee.getId(),
                    "UPDATED",
                    objectMapper.writeValueAsString(changes),
                    actorUserId
            );
        }

        return toResponse(employee);
    }

    @Transactional
    public void deleteEmployee(Long id, Long actorUserId) {
        var employee = findEmployeeForUpdate(id);
        var oldDeleted = employee.isDeleted();

        if (!employee.isDeleted()) {
            employee.markDeleted(actorUserId);

            if (employee.isDeleted()) {
                var changes = objectMapper.createObjectNode();

                var deletedChange = changes.putObject("isDeleted");
                deletedChange.put("old", oldDeleted);
                deletedChange.put("new", employee.isDeleted());

                dataAuditLogService.record(
                        "EMPLOYEE",
                        employee.getId(),
                        "DELETED",
                        objectMapper.writeValueAsString(changes),
                        actorUserId
                );
            }
        }
    }

    private Employee findEmployeeForUpdate(Long id) {
        return employeeRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new EmployeeNotFoundException(id));
    }

    private EmployeeResponse toResponse(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeCode(),
                employee.getFullName(),
                employee.isActive()
        );
    }
}