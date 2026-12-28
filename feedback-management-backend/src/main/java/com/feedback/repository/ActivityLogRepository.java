package com.feedback.repository;

import com.feedback.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {

    List<ActivityLog> findTop10ByOrderByCreatedAtDesc();

    @Query("""
            SELECT l FROM ActivityLog l
            WHERE (CAST(:action AS string) IS NULL OR l.action = :action)
              AND (CAST(:collegeId AS uuid) IS NULL OR l.collegeId = :collegeId)
              AND (CAST(:userId AS uuid) IS NULL OR l.userId = :userId)
            """)
    Page<ActivityLog> search(@Param("action") String action,
                             @Param("collegeId") UUID collegeId,
                             @Param("userId") UUID userId,
                             Pageable pageable);
}
