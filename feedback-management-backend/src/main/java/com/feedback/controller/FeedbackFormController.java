package com.feedback.controller;

import com.feedback.dto.request.FeedbackFormRequest;
import com.feedback.dto.request.FormStatusRequest;
import com.feedback.dto.request.PublishRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.FeedbackFormResponse;
import com.feedback.dto.response.PagedResponse;
import com.feedback.dto.response.PublicLinkResponse;
import com.feedback.enums.FormStatus;
import com.feedback.service.FeedbackFormService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/admin/feedback-forms")
@RequiredArgsConstructor
@Tag(name = "College Admin - Feedback Forms", description = "Create, edit, publish and share feedback forms and QR codes")
public class FeedbackFormController {

    private final FeedbackFormService feedbackFormService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a feedback form for the logged-in admin's college")
    public ApiResponse<FeedbackFormResponse> create(@Valid @RequestBody FeedbackFormRequest request,
                                                    HttpServletRequest httpRequest) {
        return ApiResponse.ok("Feedback form created successfully",
                feedbackFormService.create(request, RequestUtils.getClientIp(httpRequest)));
    }

    @GetMapping
    @Operation(summary = "List feedback forms of the logged-in admin's college")
    public ApiResponse<PagedResponse<FeedbackFormResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) FormStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction) {
        return ApiResponse.ok("Feedback forms fetched successfully",
                feedbackFormService.list(search, status, page, size, sort, direction));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one feedback form with its questions")
    public ApiResponse<FeedbackFormResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok("Feedback form fetched successfully", feedbackFormService.get(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update feedback form details")
    public ApiResponse<FeedbackFormResponse> update(@PathVariable UUID id,
                                                    @Valid @RequestBody FeedbackFormRequest request,
                                                    HttpServletRequest httpRequest) {
        return ApiResponse.ok("Feedback form updated successfully",
                feedbackFormService.update(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Soft delete a feedback form")
    public ApiResponse<Void> delete(@PathVariable UUID id, HttpServletRequest httpRequest) {
        feedbackFormService.delete(id, RequestUtils.getClientIp(httpRequest));
        return ApiResponse.ok("Feedback form deleted successfully");
    }

    @PatchMapping("/{id}/publish")
    @Operation(summary = "Publish or unpublish a feedback form. Body is optional; default is publish.")
    public ApiResponse<FeedbackFormResponse> publish(@PathVariable UUID id,
                                                     @RequestBody(required = false) PublishRequest request,
                                                     HttpServletRequest httpRequest) {
        boolean published = request == null || request.isPublishedOrDefault();
        return ApiResponse.ok(published ? "Feedback form published successfully" : "Feedback form unpublished successfully",
                feedbackFormService.publish(id, published, RequestUtils.getClientIp(httpRequest)));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change feedback form status (DRAFT, PUBLISHED, CLOSED, ARCHIVED)")
    public ApiResponse<FeedbackFormResponse> updateStatus(@PathVariable UUID id,
                                                          @Valid @RequestBody FormStatusRequest request,
                                                          HttpServletRequest httpRequest) {
        return ApiResponse.ok("Feedback form status updated successfully",
                feedbackFormService.updateStatus(id, request, RequestUtils.getClientIp(httpRequest)));
    }

    @GetMapping("/{id}/public-link")
    @Operation(summary = "Get the public feedback URL and QR code URLs for a form")
    public ApiResponse<PublicLinkResponse> publicLink(@PathVariable UUID id) {
        return ApiResponse.ok("Public link fetched successfully", feedbackFormService.getPublicLink(id));
    }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Render the QR code PNG that contains the public feedback URL")
    public ResponseEntity<byte[]> qrCode(@PathVariable UUID id,
                                         @RequestParam(required = false) Integer size) {
        byte[] png = feedbackFormService.getQrCode(id, size);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noStore())
                .body(png);
    }

    @GetMapping(value = "/{id}/qr/download", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Download the QR code PNG as an attachment")
    public ResponseEntity<byte[]> downloadQrCode(@PathVariable UUID id,
                                                 @RequestParam(required = false) Integer size) {
        byte[] png = feedbackFormService.getQrCode(id, size);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("feedback-qr-" + id + ".png")
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore())
                .body(png);
    }
}
