package com.feedback.repository;

import com.feedback.entity.FeedbackAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface FeedbackAnswerRepository extends JpaRepository<FeedbackAnswer, UUID> {

    @Query("""
            SELECT a FROM FeedbackAnswer a
            JOIN FETCH a.question q
            WHERE a.response.id = :responseId
            ORDER BY q.displayOrder ASC
            """)
    List<FeedbackAnswer> findByResponseId(@Param("responseId") UUID responseId);

    @Query("""
            SELECT ROUND(a.ratingValue), COUNT(a)
            FROM FeedbackAnswer a
            WHERE a.response.collegeId = :collegeId
              AND a.ratingValue IS NOT NULL
              AND (CAST(:formId AS uuid) IS NULL OR a.response.form.id = :formId)
            GROUP BY ROUND(a.ratingValue)
            ORDER BY ROUND(a.ratingValue)
            """)
    List<Object[]> ratingDistribution(@Param("collegeId") UUID collegeId, @Param("formId") UUID formId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM FeedbackAnswer a WHERE a.question.id = :questionId")
    int deleteByQuestionId(@Param("questionId") UUID questionId);
}
