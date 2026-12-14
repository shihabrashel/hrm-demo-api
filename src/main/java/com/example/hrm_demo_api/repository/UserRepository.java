package com.example.hrm_demo_api.repository;

import com.example.hrm_demo_api.dto.user.UserResponse;
import com.example.hrm_demo_api.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User,Long> {
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    @Query("""
    select new com.example.hrm_demo_api.dto.user.UserResponse(
        u.id, e.id, u.username, u.active
    )
    from User u, Employee e
    where e.userId = u.id and u.deleted = false
    order by u.username, u.id
    """)
    List<UserResponse> findAllEmployeeAccounts();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    boolean existsByUsernameAndIdNot(String username, Long id);

    boolean existsByIdAndActiveTrueAndDeletedFalseAndActiveSessionId(
            Long id, String activeSessionId
    );
}
