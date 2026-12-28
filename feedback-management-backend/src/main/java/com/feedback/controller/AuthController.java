package com.feedback.controller;

import com.feedback.dto.request.ChangePasswordRequest;
import com.feedback.dto.request.LoginRequest;
import com.feedback.dto.request.RefreshTokenRequest;
import com.feedback.dto.response.ApiResponse;
import com.feedback.dto.response.AuthResponse;
import com.feedback.dto.response.UserResponse;
import com.feedback.service.AuthService;
import com.feedback.util.RequestUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Login, token refresh, logout, profile and password management")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Login with email and password and receive access + refresh tokens")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.ok("Login successful", authService.login(request, RequestUtils.getClientIp(httpRequest)));
    }

    @PostMapping("/refresh")
    @SecurityRequirements
    @Operation(summary = "Exchange a valid refresh token for a new access + refresh token pair")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.ok("Token refreshed successfully",
                authService.refresh(request, RequestUtils.getClientIp(httpRequest)));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout, revoke the current access token and all refresh tokens")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest) {
        authService.logout(RequestUtils.bearerToken(httpRequest), RequestUtils.getClientIp(httpRequest));
        return ApiResponse.ok("Logged out successfully");
    }

    @GetMapping("/me")
    @Operation(summary = "Get the profile of the logged-in user")
    public ApiResponse<UserResponse> me() {
        return ApiResponse.ok("Profile fetched successfully", authService.me());
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change the password of the logged-in user")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(request);
        return ApiResponse.ok("Password changed successfully");
    }
}
