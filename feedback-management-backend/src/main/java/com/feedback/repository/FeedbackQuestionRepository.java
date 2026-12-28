package com.feedback.repository;

import com.feedback.entity.FeedbackQuestion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FeedbackQuestionRepository extends JpaRepository<FeedbackQuestion, UUID> {

    @Query("SELECT q FROM FeedbackQuestion q WHERE q.form.id = :formId ORDER BY q.displayOrder ASC, q.createdAt ASC")
    List<FeedbackQuestion> findByFormId(@Param("formId") UUID formId);

    @EntityGraph(attributePaths = {"form", "form.college"})
    @Query("SELECT q FROM FeedbackQuestion q WHERE q.id = :id")
    Optional<FeedbackQuestion> findWithFormById(@Param("id") UUID id);

    @Query("SELECT COALESCE(MAX(q.displayOrder), 0) FROM FeedbackQuestion q WHERE q.form.id = :formId")
    int findMaxDisplayOrder(@Param("formId") UUID formId);

    long countByForm_Id(UUID formId);
}
