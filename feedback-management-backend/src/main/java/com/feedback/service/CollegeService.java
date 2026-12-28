package com.feedback.service;

import com.feedback.dto.request.CollegeCreateRequest;
import com.feedback.dto.request.CollegeStatusRequest;
import com.feedback.dto.request.CollegeUpdateRequest;
import com.feedback.dto.response.CollegeResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.enums.CollegeStatus;

import java.util.UUID;

public interface CollegeService {

    CollegeResponse create(CollegeCreateRequest request, String ipAddress);

    PagedResponse<CollegeResponse> list(String search, CollegeStatus status, int page, int size, String sort, String direction);

    CollegeResponse get(UUID collegeId);

    CollegeResponse update(UUID collegeId, CollegeUpdateRequest request, String ipAddress);

    CollegeResponse updateStatus(UUID collegeId, CollegeStatusRequest request, String ipAddress);

    void delete(UUID collegeId, String ipAddress);
}
