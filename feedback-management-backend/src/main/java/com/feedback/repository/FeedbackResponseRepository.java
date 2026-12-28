package com.feedback.repository;

import com.feedback.entity.FeedbackResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedbackResponseRepository extends JpaRepository<FeedbackResponse, UUID> {

    @EntityGraph(attributePaths = {"form"})
    @Query("SELECT r FROM FeedbackResponse r WHERE r.id = :id")
    Optional<FeedbackResponse> findWithFormById(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"form"})
    List<FeedbackResponse> findTop5ByCollegeIdOrderByCreatedAtDesc(UUID collegeId);

    @EntityGraph(attributePaths = {"form"})
    @Query("""
            SELECT r FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
              AND (CAST(:formId AS uuid) IS NULL OR r.form.id = :formId)
              AND (CAST(:fromDate AS timestamp) IS NULL OR r.createdAt >= :fromDate)
              AND (CAST(:toDate AS timestamp) IS NULL OR r.createdAt < :toDate)
              AND (CAST(:minRating AS double) IS NULL OR r.averageRating >= :minRating)
              AND (CAST(:maxRating AS double) IS NULL OR r.averageRating <= :maxRating)
              AND (CAST(:search AS string) IS NULL
                   OR LOWER(COALESCE(r.respondentName, '')) LIKE :search
                   OR LOWER(COALESCE(r.respondentEmail, '')) LIKE :search)
            """)
    Page<FeedbackResponse> search(@Param("collegeId") UUID collegeId,
                                  @Param("formId") UUID formId,
                                  @Param("fromDate") LocalDateTime fromDate,
                                  @Param("toDate") LocalDateTime toDate,
                                  @Param("minRating") Double minRating,
                                  @Param("maxRating") Double maxRating,
                                  @Param("search") String search,
                                  Pageable pageable);

    long countByCollegeId(UUID collegeId);

    long countByForm_Id(UUID formId);

    long countByCollegeIdAndCreatedAtBetween(UUID collegeId, LocalDateTime from, LocalDateTime to);

    @Query("""
            SELECT COUNT(r) FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
              AND (CAST(:formId AS uuid) IS NULL OR r.form.id = :formId)
            """)
    long countFiltered(@Param("collegeId") UUID collegeId, @Param("formId") UUID formId);

    @Query("""
            SELECT AVG(r.averageRating) FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
              AND (CAST(:formId AS uuid) IS NULL OR r.form.id = :formId)
            """)
    Double averageRating(@Param("collegeId") UUID collegeId, @Param("formId") UUID formId);

    @Query("""
            SELECT YEAR(r.createdAt), MONTH(r.createdAt), COUNT(r)
            FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
              AND r.createdAt >= :since
              AND (CAST(:formId AS uuid) IS NULL OR r.form.id = :formId)
            GROUP BY YEAR(r.createdAt), MONTH(r.createdAt)
            ORDER BY YEAR(r.createdAt), MONTH(r.createdAt)
            """)
    List<Object[]> monthlyTrend(@Param("collegeId") UUID collegeId,
                                @Param("formId") UUID formId,
                                @Param("since") LocalDateTime since);

    @Query("""
            SELECT r.form.id, COUNT(r), AVG(r.averageRating), MAX(r.createdAt)
            FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
            GROUP BY r.form.id
            """)
    List<Object[]> summarizeByForm(@Param("collegeId") UUID collegeId);

    @Query("""
            SELECT r.anonymous, COUNT(r) FROM FeedbackResponse r
            WHERE r.collegeId = :collegeId
              AND (CAST(:formId AS uuid) IS NULL OR r.form.id = :formId)
            GROUP BY r.anonymous
            """)
    List<Object[]> countByAnonymous(@Param("collegeId") UUID collegeId, @Param("formId") UUID formId);
}
