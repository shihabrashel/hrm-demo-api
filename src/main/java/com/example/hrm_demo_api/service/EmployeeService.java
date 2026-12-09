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

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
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

        return toResponse(employeeRepository.save(employee));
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

        employee.updateDetails(
                employeeCode,
                request.fullName().strip(),
                request.isActive(),
                actorUserId
        );

        return toResponse(employee);
    }

    @Transactional
    public void deleteEmployee(Long id, Long actorUserId) {
        Employee employee = findEmployeeForUpdate(id);

        if (!employee.isDeleted()) {
            employee.markDeleted(actorUserId);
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