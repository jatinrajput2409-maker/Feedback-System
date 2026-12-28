package com.feedback.service.impl;

import com.feedback.dto.response.ActivityLogResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.entity.ActivityLog;
import com.feedback.repository.ActivityLogRepository;
import com.feedback.service.ActivityLogService;
import com.feedback.util.PaginationUtils;
import com.feedback.util.RequestUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ActivityLogServiceImpl implements ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    @Override
    @Transactional
    public void log(UUID userId,
                    UUID collegeId,
                    String action,
                    String entityType,
                    UUID entityId,
                    String description,
                    String ipAddress) {
        ActivityLog entry = ActivityLog.builder()
                .userId(userId)
                .collegeId(collegeId)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(RequestUtils.truncate(description, 1000))
                .ipAddress(RequestUtils.truncate(ipAddress, 64))
                .build();
        activityLogRepository.save(entry);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<ActivityLogResponse> list(String action, UUID collegeId, UUID userId, int page, int size) {
        String normalizedAction = PaginationUtils.trimToNull(action);
        if (normalizedAction != null) {
            normalizedAction = normalizedAction.toUpperCase();
        }
        Pageable pageable = PaginationUtils.pageable(page, size, "createdAt");
        Page<ActivityLog> result = activityLogRepository.search(normalizedAction, collegeId, userId, pageable);
        return PagedResponse.of(result, result.getContent().stream().map(this::toResponse).toList());
    }

    private ActivityLogResponse toResponse(ActivityLog entry) {
        return new ActivityLogResponse(
                entry.getId(),
                entry.getUserId(),
                entry.getCollegeId(),
                entry.getAction(),
                entry.getEntityType(),
                entry.getEntityId(),
                entry.getDescription(),
                entry.getIpAddress(),
                entry.getCreatedAt()
        );
    }
}
