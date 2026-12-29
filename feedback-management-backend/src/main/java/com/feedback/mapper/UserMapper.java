package com.feedback.mapper;

import com.feedback.dto.response.AdminResponse;
import com.feedback.dto.response.UserResponse;
import com.feedback.entity.College;
import com.feedback.entity.User;
import com.feedback.enums.AdminModule;
import com.feedback.enums.RoleName;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    public UserResponse toUserResponse(User user) {
        College college = user.getCollege();
        RoleName role = user.getRole() != null ? user.getRole().getName() : null;
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                role,
                user.getStatus(),
                college != null ? college.getId() : null,
                college != null ? college.getName() : null,
                college != null ? college.getCode() : null,
                college != null ? college.getStatus() : null,
                user.getLastLoginAt(),
                user.getCreatedAt(),
                role == RoleName.COLLEGE_ADMIN && college != null
                        ? AdminModule.enabledKeys(college.getEnabledModules())
                        : null
        );
    }

    public AdminResponse toAdminResponse(User user, String temporaryPassword) {
        College college = user.getCollege();
        return new AdminResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole().getName(),
                user.getStatus(),
                college != null ? college.getId() : null,
                college != null ? college.getName() : null,
                college != null ? college.getCode() : null,
                user.getLastLoginAt(),
                user.getCreatedAt(),
                temporaryPassword
        );
    }
}
