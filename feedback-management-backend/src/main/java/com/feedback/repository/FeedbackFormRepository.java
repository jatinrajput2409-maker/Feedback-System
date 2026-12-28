package com.feedback.repository;

import com.feedback.entity.FeedbackForm;
import com.feedback.enums.FormStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedbackFormRepository extends JpaRepository<FeedbackForm, UUID> {

    @EntityGraph(attributePaths = {"college"})
    @Query("SELECT f FROM FeedbackForm f WHERE f.id = :id")
    Optional<FeedbackForm> findWithCollegeById(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"college"})
    @Query("SELECT f FROM FeedbackForm f WHERE f.id = :id AND f.college.id = :collegeId")
    Optional<FeedbackForm> findByIdAndCollegeId(@Param("id") UUID id, @Param("collegeId") UUID collegeId);

    @EntityGraph(attributePaths = {"college"})
    Optional<FeedbackForm> findByPublicToken(String publicToken);

    boolean existsByPublicToken(String publicToken);

    @EntityGraph(attributePaths = {"college"})
    @Query("""
            SELECT f FROM FeedbackForm f
            WHERE f.college.id = :collegeId
              AND (:status IS NULL OR f.status = :status)
              AND (CAST(:search AS string) IS NULL
                   OR LOWER(f.title) LIKE :search
                   OR LOWER(COALESCE(f.description, '')) LIKE :search)
            """)
    Page<FeedbackForm> search(@Param("collegeId") UUID collegeId,
                              @Param("status") FormStatus status,
                              @Param("search") String search,
                              Pageable pageable);

    List<FeedbackForm> findAllByCollege_IdOrderByCreatedAtDesc(UUID collegeId);

    long countByCollege_Id(UUID collegeId);

    long countByCollege_IdAndStatus(UUID collegeId, FormStatus status);

    long countByStatus(FormStatus status);
}
