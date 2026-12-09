package com.example.hrm_demo_api.entity;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Getter;

@Getter
@Entity
@Table(name = "employees")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "employee_code", nullable = false, unique = true, length = 50)
    private String employeeCode;

    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;

    @Column(name = "user_id", unique = true)
    private Long userId;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_on", nullable = false, updatable = false)
    private LocalDateTime createdOn;

    @Column(name = "created_by", updatable = false)
    private Long createdBy;

    @Column(name = "updated_on")
    private LocalDateTime updatedOn;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted;

    protected Employee() {
    }

    public Employee(String employeeCode, String fullName, Long createdBy) {
        this.employeeCode = employeeCode;
        this.fullName = fullName;
        this.createdBy = createdBy;
    }

    @PrePersist
    private void setCreationTimestamp() {
        createdOn = LocalDateTime.now(ZoneOffset.UTC);
    }

    @PreUpdate
    private void setUpdateTimestamp() {
        updatedOn = LocalDateTime.now(ZoneOffset.UTC);
    }


    public void updateDetails(
            String employeeCode, String fullName, boolean active, Long actorUserId
    ) {
        this.employeeCode = employeeCode;
        this.fullName = fullName;
        this.active = active;
        this.updatedBy = actorUserId;
    }

    public void deactivate(Long actorUserId) {
        this.active = false;
        this.updatedBy = actorUserId;
    }

    public void markDeleted(Long actorUserId) {
        this.deleted = true;
        this.updatedBy = actorUserId;
    }
    public void linkUser(Long userId, Long actorUserId) {
        this.userId = userId;
        this.updatedBy = actorUserId;
    }
}