package com.feedback.repository;

import com.feedback.entity.FeedbackOption;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FeedbackOptionRepository extends JpaRepository<FeedbackOption, UUID> {

    List<FeedbackOption> findByQuestion_IdOrderByDisplayOrderAsc(UUID questionId);
}
