package com.feedback.controller;

import com.feedback.dto.request.AccessControlUpdateRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.CollegeAccessResponse;
import com.feedback.service.SuperAdminService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/superadmin/access-control")
@RequiredArgsConstructor
@Tag(name = "Super Admin - Access Control", description = "Choose which modules each college admin can see")
public class AccessControlController {

    private final SuperAdminService superAdminService;

    @GetMapping
    @Operation(summary = "List colleges with their enabled admin modules")
    public ApiResponse<List<CollegeAccessResponse>> list() {
        return ApiResponse.ok("Access control settings fetched successfully", superAdminService.accessControlList());
    }

    @PutMapping("/{collegeId}")
    @Operation(summary = "Set the enabled admin modules for a college")
    public ApiResponse<CollegeAccessResponse> update(@PathVariable UUID collegeId,
                                                     @Valid @RequestBody AccessControlUpdateRequest request,
                                                     HttpServletRequest httpRequest) {
        return ApiResponse.ok("Access control settings updated successfully",
                superAdminService.updateAccessControl(collegeId, request, RequestUtils.getClientIp(httpRequest)));
    }
}
