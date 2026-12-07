package com.example.hrm_demo_api.repository;

import com.example.hrm_demo_api.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role,Long> {
    Optional<Role> findByCodeAndActiveTrue(String code);
}
