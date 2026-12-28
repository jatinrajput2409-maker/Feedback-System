package com.feedback.controller;

import com.feedback.dto.request.AdminCreateRequest;
import com.feedback.dto.request.AdminStatusRequest;
import com.feedback.dto.request.AdminUpdateRequest;
import com.feedback.dto.request.ResetPasswordRequest;
import com.feedback.dto.response.AdminResponse;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.ResetPasswordResponse;
import com.feedback.enums.UserStatus;
import com.feedback.service.AdminService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/superadmin/admins")
@RequiredArgsConstructor
@Tag(name = "Super Admin - Administrators", description = "Create and manage college administrators")
public class AdminController {

    private final AdminService adminService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a college administrator. If password is omitted a temporary password is generated and returned once.")
    public ApiResponse<AdminResponse> create(@Valid @RequestBody AdminCreateRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.ok("College administrator created successfully",
                adminService.create(request, RequestUtils.getClientIp(httpRequest)));
    }

    @GetMapping
    @Operation(summary = "List college administrators with optional search, college, status filter and pagination")
    public ApiResponse<PagedResponse<AdminResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) UUID collegeId,
            @RequestParam(required = false) UserStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction) {
        return ApiResponse.ok("Administrators fetched successfully",
                adminService.list(search, collegeId, status, page, size, sort, direction));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a college administrator")
    public ApiResponse<AdminResponse> update(@PathVariable UUID id,
                                             @Valid @RequestBody AdminUpdateRequest request,
                                             HttpServletRequest httpRequest) {
        return ApiResponse.ok("Administrator updated successfully",
                adminService.update(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a college administrator")
    public ApiResponse<AdminResponse> updateStatus(@PathVariable UUID id,
                                                   @Valid @RequestBody AdminStatusRequest request,
                                                   HttpServletRequest httpRequest) {
        return ApiResponse.ok("Administrator status updated successfully",
                adminService.updateStatus(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @PostMapping("/{id}/reset-password")
    @Operation(summary = "Reset an administrator password. If newPassword is omitted a temporary password is generated and returned once.")
    public ApiResponse<ResetPasswordResponse> resetPassword(@PathVariable UUID id,
                                                            @Valid @RequestBody(required = false) ResetPasswordRequest request,
                                                            HttpServletRequest httpRequest) {
        ResetPasswordResponse response = adminService.resetPassword(id, request, RequestUtils.getClientIp(httpRequest));
        return ApiResponse.ok(response.message(), response);
    }
}
