package com.feedback.controller;

import com.feedback.dto.request.CollegeCreateRequest;
import com.feedback.dto.request.CollegeStatusRequest;
import com.feedback.dto.request.CollegeUpdateRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.CollegeResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.enums.CollegeStatus;
import com.feedback.service.CollegeService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/superadmin/colleges")
@RequiredArgsConstructor
@Tag(name = "Super Admin - Colleges", description = "Onboard, update, activate, deactivate and delete colleges")
public class CollegeController {

    private final CollegeService collegeService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create and onboard a new college")
    public ApiResponse<CollegeResponse> create(@Valid @RequestBody CollegeCreateRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.ok("College created successfully",
                collegeService.create(request, RequestUtils.getClientIp(httpRequest)));
    }

    @GetMapping
    @Operation(summary = "List colleges with optional search, status filter and pagination")
    public ApiResponse<PagedResponse<CollegeResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) CollegeStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction) {
        return ApiResponse.ok("Colleges fetched successfully", collegeService.list(search, status, page, size, sort, direction));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one college by id")
    public ApiResponse<CollegeResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("College fetched successfully", collegeService.get(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update college details")
    public ApiResponse<CollegeResponse> update(@PathVariable UUID id,
                                               @Valid @RequestBody CollegeUpdateRequest request,
                                               HttpServletRequest httpRequest) {
        return ApiResponse.ok("College updated successfully",
                collegeService.update(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a college")
    public ApiResponse<CollegeResponse> updateStatus(@PathVariable UUID id,
                                                     @Valid @RequestBody CollegeStatusRequest request,
                                                     HttpServletRequest httpRequest) {
        return ApiResponse.ok("College status updated successfully",
                collegeService.updateStatus(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete a college")
    public ApiResponse<Void> delete(@PathVariable UUID id, HttpServletRequest httpRequest) {
        collegeService.delete(id, RequestUtils.getClientIp(httpRequest));
        return ApiResponse.ok("College deleted successfully");
    }
}
