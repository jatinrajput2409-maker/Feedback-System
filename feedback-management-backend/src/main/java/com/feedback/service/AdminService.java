package com.feedback.service;

import com.feedback.dto.request.AdminCreateRequest;
import com.feedback.dto.request.AdminStatusRequest;
import com.feedback.dto.request.AdminUpdateRequest;
import com.feedback.dto.request.ResetPasswordRequest;
import com.feedback.dto.response.AdminResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.ResetPasswordResponse;
import com.feedback.enums.UserStatus;

import java.util.UUID;

public interface AdminService {

    AdminResponse create(AdminCreateRequest request, String ipAddress);

    PagedResponse<AdminResponse> list(String search, UUID collegeId, UserStatus status, int page, int size, String sort, String direction);

    AdminResponse update(UUID adminId, AdminUpdateRequest request, String ipAddress);

    AdminResponse updateStatus(UUID adminId, AdminStatusRequest request, String ipAddress);

    ResetPasswordResponse resetPassword(UUID adminId, ResetPasswordRequest request, String ipAddress);
}
