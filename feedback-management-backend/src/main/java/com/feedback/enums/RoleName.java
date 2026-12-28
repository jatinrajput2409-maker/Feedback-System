package com.feedback.enums;

public enum RoleName {
    SUPER_ADMIN,
    COLLEGE_ADMIN;

    public String authority() {
        return "ROLE_" + name();
    }
}
