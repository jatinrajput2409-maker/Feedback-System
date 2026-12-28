package com.feedback.repository;

import com.feedback.entity.College;
import com.feedback.enums.CollegeStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CollegeRepository extends JpaRepository<College, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    long countByStatus(CollegeStatus status);

    @Query("""
            SELECT c FROM College c
            WHERE (:status IS NULL OR c.status = :status)
              AND (CAST(:search AS string) IS NULL
                   OR LOWER(c.name) LIKE :search
                   OR LOWER(c.code) LIKE :search
                   OR LOWER(c.email) LIKE :search
                   OR LOWER(COALESCE(c.city, '')) LIKE :search)
            """)
    Page<College> search(@Param("search") String search,
                         @Param("status") CollegeStatus status,
                         Pageable pageable);

    List<College> findTop5ByOrderByCreatedAtDesc();
}
