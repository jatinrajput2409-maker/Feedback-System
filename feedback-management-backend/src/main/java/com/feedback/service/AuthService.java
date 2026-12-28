package com.feedback.service;

import com.feedback.dto.request.ChangePasswordRequest;
import com.feedback.dto.request.LoginRequest;
import com.feedback.dto.request.RefreshTokenRequest;
import com.feedback.dto.response.AuthResponse;
import com.feedback.dto.response.UserResponse;

public interface AuthService {

    AuthResponse login(LoginRequest request, String ipAddress);

    AuthResponse refresh(RefreshTokenRequest request, String ipAddress);

    void logout(String accessToken, String ipAddress);

    UserResponse me();

    void changePassword(ChangePasswordRequest request);
}
