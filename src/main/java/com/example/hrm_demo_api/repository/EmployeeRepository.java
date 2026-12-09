package com.example.hrm_demo_api.repository;

import com.example.hrm_demo_api.entity.Employee;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    boolean existsByEmployeeCode(String employeeCode);

    List<Employee> findAllByDeletedFalseOrderByEmployeeCodeAsc();

    Optional<Employee> findByIdAndDeletedFalse(Long id);

    boolean existsByEmployeeCodeAndIdNot(String employeeCode, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where e.id = :id")
    Optional<Employee> findByIdForUpdate(@Param("id") Long id);

    Optional<Employee> findByUserId(Long userId);
}