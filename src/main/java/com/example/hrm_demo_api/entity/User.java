package com.example.hrm_demo_api.entity;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.Set;

@Getter
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "username", nullable = false, unique = true, length = 100)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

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

    @Column(name = "email", length = 254)
    private String email;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "active_session_id", length = 36)
    private String activeSessionId;

    protected User(){

    }

    public User(String username, String email, String passwordHash, Long createdBy) {
        this.username = username;
        this.email= email;
        this.passwordHash = passwordHash;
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

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();

    public void assignRole(Role role) {
        roles.add(role);
    }

    public void markDeleted(Long actorUserId) {
        this.deleted = true;
        this.updatedBy = actorUserId;
    }

    public void updateDetails(String username, boolean active, Long actorUserId) {
        this.username = username;
        this.active = active;
        this.updatedBy = actorUserId;
    }
    public void changePasswordHash(String passwordHash, Long updatedBy) {
        this.passwordHash = passwordHash;
        this.updatedBy = updatedBy;
    }

    public void changeActiveStatus(boolean active, Long updatedBy) {
        this.active = active;
        this.updatedBy = updatedBy;
    }

    public void activateVerifiedSession(String sessionId, LocalDateTime verifiedAt) {
        this.activeSessionId = sessionId;
        this.emailVerifiedAt = verifiedAt;
    }

    public void clearActiveSession() {
        this.activeSessionId = null;
    }
}
