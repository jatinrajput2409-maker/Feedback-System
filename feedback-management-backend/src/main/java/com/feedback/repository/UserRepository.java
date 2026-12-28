package com.feedback.repository;

import com.feedback.entity.User;
import com.feedback.enums.RoleName;
import com.feedback.enums.UserStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    @EntityGraph(attributePaths = {"role", "college"})
    Optional<User> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"role", "college"})
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findWithDetailsById(@Param("id") UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    long countByRole_Name(RoleName roleName);

    long countByRole_NameAndStatus(RoleName roleName, UserStatus status);

    long countByCollege_Id(UUID collegeId);

    @Query("""
            SELECT u FROM User u
            LEFT JOIN u.college c
            WHERE u.role.name = :role
              AND (CAST(:collegeId AS uuid) IS NULL OR c.id = :collegeId)
              AND (:status IS NULL OR u.status = :status)
              AND (CAST(:search AS string) IS NULL
                   OR LOWER(u.fullName) LIKE :search
                   OR LOWER(u.email) LIKE :search
                   OR LOWER(COALESCE(c.name, '')) LIKE :search)
            """)
    @EntityGraph(attributePaths = {"role", "college"})
    Page<User> searchAdmins(@Param("role") RoleName role,
                            @Param("collegeId") UUID collegeId,
                            @Param("status") UserStatus status,
                            @Param("search") String search,
                            Pageable pageable);
}
