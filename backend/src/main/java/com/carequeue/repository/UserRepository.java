package com.carequeue.repository;

import com.carequeue.entity.AccountStatus;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.User;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    long countByRolesNameAndAccountStatus(RoleName roleName, AccountStatus accountStatus);

    @Query("""
            SELECT u FROM User u
            WHERE (:role IS NULL OR EXISTS (SELECT 1 FROM u.roles r WHERE r.name = :role))
              AND (:status IS NULL OR u.accountStatus = :status)
              AND (:search IS NULL OR LOWER(u.fullName) LIKE :search OR LOWER(u.email) LIKE :search)
            """)
    Page<User> findByFilters(
            @Param("role") RoleName role,
            @Param("status") AccountStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
