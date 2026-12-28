package com.feedback.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.feedback.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class SuperAdminIntegrationTest extends IntegrationTestSupport {

    @Test
    void superAdminLoginReturnsTokensAndProfile() throws Exception {
        ApiResult login = doPost("/api/auth/login", null,
                Map.of("email", SUPER_ADMIN_EMAIL, "password", SUPER_ADMIN_PASSWORD), 200);

        assertThat(login.body().get("success").asBoolean()).isTrue();
        assertThat(login.body().get("message").asText()).isEqualTo("Login successful");
        JsonNode data = login.data();
        String accessToken = data.get("accessToken").asText();
        assertThat(accessToken).isNotBlank();
        assertThat(data.get("refreshToken").asText()).isNotBlank();
        assertThat(data.get("tokenType").asText()).isEqualTo("Bearer");
        assertThat(data.get("expiresIn").asLong()).isPositive();

        JsonNode user = data.get("user");
        assertThat(user.get("email").asText()).isEqualTo(SUPER_ADMIN_EMAIL);
        assertThat(user.get("role").asText()).isEqualTo("SUPER_ADMIN");
        assertThat(user.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(user.has("passwordHash")).isFalse();
        assertThat(user.has("password")).isFalse();
        assertThat(login.body().toString().toLowerCase()).doesNotContain("passwordhash");
        assertThat(login.body().toString()).doesNotContain(SUPER_ADMIN_PASSWORD);

        ApiResult me = doGet("/api/auth/me", accessToken, 200);
        assertThat(me.data().get("email").asText()).isEqualTo(SUPER_ADMIN_EMAIL);
        assertThat(me.data().get("role").asText()).isEqualTo("SUPER_ADMIN");
        assertThat(me.data().get("collegeId").isNull()).isTrue();
    }

    @Test
    void loginRejectsBadCredentialsWithSafeErrorEnvelope() throws Exception {
        ApiResult wrongPassword = doPost("/api/auth/login", null,
                Map.of("email", SUPER_ADMIN_EMAIL, "password", "WrongPassword@1"), 401);
        assertThat(wrongPassword.body().get("success").asBoolean()).isFalse();
        assertThat(wrongPassword.body().get("message").asText()).isEqualTo("Invalid email or password.");
        assertThat(wrongPassword.body().get("data").isNull()).isTrue();
        assertThat(wrongPassword.body().get("timestamp").asText()).isNotBlank();

        doPost("/api/auth/login", null,
                Map.of("email", "nobody@test.com", "password", "SomePassword@1"), 401);

        ApiResult invalidPayload = doPost("/api/auth/login", null,
                Map.of("email", "not-an-email", "password", ""), 400);
        assertThat(invalidPayload.body().get("success").asBoolean()).isFalse();
        assertThat(invalidPayload.body().get("data").get("email").asText()).isNotBlank();
    }

    @Test
    void protectedEndpointsRequireValidJwt() throws Exception {
        ApiResult noToken = doGet("/api/superadmin/dashboard", null, 401);
        assertThat(noToken.body().get("success").asBoolean()).isFalse();
        assertThat(noToken.body().get("data").isNull()).isTrue();

        doGet("/api/superadmin/dashboard", "not-a-real-token", 401);
        doGet("/api/auth/me", null, 401);
        doPost("/api/admin/feedback-forms", null, Map.of("title", "No token"), 401);
        doGet("/api/admin/feedback-responses", "eyJhbGciOiJIUzI1NiJ9.tampered.signature", 401);
    }

    @Test
    void refreshTokenRotationAndReuseDetection() throws Exception {
        ApiResult login = doPost("/api/auth/login", null,
                Map.of("email", SUPER_ADMIN_EMAIL, "password", SUPER_ADMIN_PASSWORD), 200);
        String refresh1 = login.data().get("refreshToken").asText();

        ApiResult refreshed = doPost("/api/auth/refresh", null, Map.of("refreshToken", refresh1), 200);
        String access2 = refreshed.data().get("accessToken").asText();
        String refresh2 = refreshed.data().get("refreshToken").asText();
        assertThat(access2).isNotBlank();
        assertThat(refresh2).isNotBlank().isNotEqualTo(refresh1);

        doGet("/api/auth/me", access2, 200);

        // Reusing an already rotated refresh token is rejected and revokes every session of the user.
        doPost("/api/auth/refresh", null, Map.of("refreshToken", refresh1), 401);
        doPost("/api/auth/refresh", null, Map.of("refreshToken", refresh2), 401);

        // Access tokens cannot be used as refresh tokens and malformed tokens are rejected.
        doPost("/api/auth/refresh", null, Map.of("refreshToken", access2), 401);
        doPost("/api/auth/refresh", null, Map.of("refreshToken", "not-a-token"), 401);
        doPost("/api/auth/refresh", null, Map.of("refreshToken", ""), 400);
    }

    @Test
    void logoutRevokesAccessTokenAndRefreshTokens() throws Exception {
        ApiResult login = doPost("/api/auth/login", null,
                Map.of("email", SUPER_ADMIN_EMAIL, "password", SUPER_ADMIN_PASSWORD), 200);
        String accessToken = login.data().get("accessToken").asText();
        String refreshToken = login.data().get("refreshToken").asText();

        doGet("/api/auth/me", accessToken, 200);
        doPost("/api/auth/logout", accessToken, null, 200);

        ApiResult afterLogout = doGet("/api/auth/me", accessToken, 401);
        assertThat(afterLogout.body().get("message").asText()).containsIgnoringCase("revoked");
        doPost("/api/auth/refresh", null, Map.of("refreshToken", refreshToken), 401);
        doGet("/api/superadmin/dashboard", accessToken, 401);
    }

    @Test
    void superAdminOnboardsCollegeAndManagesAdministrators() throws Exception {
        String superToken = loginSuperAdmin();

        // ---- College onboarding ----
        ApiResult created = createCollege(superToken, "abc-eng", "ABC Engineering College", "info@abc.edu");
        JsonNode college = created.data();
        UUID collegeId = uuid(college, "id");
        assertThat(college.get("code").asText()).isEqualTo("ABC-ENG");
        assertThat(college.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(college.get("adminCount").asLong()).isZero();
        assertThat(college.get("city").asText()).isEqualTo("Indore");

        // duplicates and validation errors
        doPost("/api/superadmin/colleges", superToken,
                Map.of("name", "Other College", "code", "ABC-ENG", "email", "other@abc.edu"), 409);
        doPost("/api/superadmin/colleges", superToken,
                Map.of("name", "Other College", "code", "OTHER", "email", "info@abc.edu"), 409);
        doPost("/api/superadmin/colleges", superToken,
                Map.of("name", "", "code", "BAD CODE!", "email", "not-an-email"), 400);

        // list, search and get
        ApiResult list = doGet("/api/superadmin/colleges?search=abc-eng&status=ACTIVE", superToken, 200);
        assertThat(list.data().get("totalElements").asLong()).isEqualTo(1);
        assertThat(list.data().get("content").get(0).get("id").asText()).isEqualTo(collegeId.toString());

        ApiResult fetched = doGet("/api/superadmin/colleges/" + collegeId, superToken, 200);
        assertThat(fetched.data().get("name").asText()).isEqualTo("ABC Engineering College");
        doGet("/api/superadmin/colleges/" + UUID.randomUUID(), superToken, 404);

        // update college
        Map<String, Object> collegeUpdate = new LinkedHashMap<>();
        collegeUpdate.put("name", "ABC Institute of Technology");
        collegeUpdate.put("email", "contact@abc.edu");
        collegeUpdate.put("city", "Bhopal");
        ApiResult updatedCollege = doPut("/api/superadmin/colleges/" + collegeId, superToken, collegeUpdate, 200);
        assertThat(updatedCollege.data().get("name").asText()).isEqualTo("ABC Institute of Technology");
        assertThat(updatedCollege.data().get("city").asText()).isEqualTo("Bhopal");

        // ---- Administrator creation with a generated temporary password ----
        ApiResult adminCreated = doPost("/api/superadmin/admins", superToken, Map.of(
                "collegeId", collegeId.toString(),
                "fullName", "Priya Sharma",
                "email", "Priya@abc.edu",
                "phone", "+91 9876543210"), 201);
        JsonNode admin = adminCreated.data();
        UUID adminId = uuid(admin, "id");
        String temporaryPassword = admin.get("temporaryPassword").asText();
        assertThat(temporaryPassword).hasSize(12);
        assertThat(admin.get("email").asText()).isEqualTo("priya@abc.edu");
        assertThat(admin.get("role").asText()).isEqualTo("COLLEGE_ADMIN");
        assertThat(admin.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(admin.get("collegeId").asText()).isEqualTo(collegeId.toString());
        assertThat(adminCreated.body().toString().toLowerCase()).doesNotContain("passwordhash");

        // duplicate admin email is rejected
        doPost("/api/superadmin/admins", superToken, Map.of(
                "collegeId", collegeId.toString(), "fullName", "Duplicate", "email", "priya@abc.edu",
                "password", "Admin@12345"), 409);

        // list administrators filtered by college
        ApiResult admins = doGet("/api/superadmin/admins?collegeId=" + collegeId, superToken, 200);
        assertThat(admins.data().get("totalElements").asLong()).isEqualTo(1);
        assertThat(admins.data().get("content").get(0).get("id").asText()).isEqualTo(adminId.toString());

        // update administrator
        ApiResult adminUpdated = doPut("/api/superadmin/admins/" + adminId, superToken, Map.of(
                "fullName", "Priya S. Sharma", "email", "priya@abc.edu", "phone", "+91 9876543210"), 200);
        assertThat(adminUpdated.data().get("fullName").asText()).isEqualTo("Priya S. Sharma");

        // ---- College admin login with the temporary password ----
        ApiResult adminLogin = doPost("/api/auth/login", null,
                Map.of("email", "priya@abc.edu", "password", temporaryPassword), 200);
        String adminToken = adminLogin.data().get("accessToken").asText();
        String adminRefresh = adminLogin.data().get("refreshToken").asText();
        assertThat(adminLogin.data().get("user").get("role").asText()).isEqualTo("COLLEGE_ADMIN");
        assertThat(adminLogin.data().get("user").get("collegeId").asText()).isEqualTo(collegeId.toString());

        ApiResult me = doGet("/api/auth/me", adminToken, 200);
        assertThat(me.data().get("collegeName").asText()).isEqualTo("ABC Institute of Technology");

        // ---- Change password ----
        doPost("/api/auth/change-password", adminToken, Map.of(
                "currentPassword", temporaryPassword, "newPassword", "NewPass@1234"), 200);
        doPost("/api/auth/refresh", null, Map.of("refreshToken", adminRefresh), 401);
        doPost("/api/auth/login", null, Map.of("email", "priya@abc.edu", "password", temporaryPassword), 401);
        String adminToken2 = login("priya@abc.edu", "NewPass@1234");
        doPost("/api/auth/change-password", adminToken2, Map.of(
                "currentPassword", "wrong-password", "newPassword", "Another@1234"), 400);
        doPost("/api/auth/change-password", adminToken2, Map.of(
                "currentPassword", "NewPass@1234", "newPassword", "NewPass@1234"), 400);

        // ---- College deactivation blocks admin access ----
        ApiResult deactivated = doPatch("/api/superadmin/colleges/" + collegeId + "/status",
                superToken, Map.of("status", "INACTIVE"), 200);
        assertThat(deactivated.data().get("status").asText()).isEqualTo("INACTIVE");

        doGet("/api/admin/dashboard", adminToken2, 401);
        ApiResult blockedLogin = doPost("/api/auth/login", null,
                Map.of("email", "priya@abc.edu", "password", "NewPass@1234"), 403);
        assertThat(blockedLogin.body().get("message").asText()).containsIgnoringCase("college account is inactive");

        ApiResult reactivated = doPatch("/api/superadmin/colleges/" + collegeId + "/status",
                superToken, Map.of("status", "ACTIVE"), 200);
        assertThat(reactivated.data().get("status").asText()).isEqualTo("ACTIVE");
        String adminToken3 = login("priya@abc.edu", "NewPass@1234");
        doGet("/api/admin/dashboard", adminToken3, 200);

        // ---- Administrator deactivation and reactivation ----
        ApiResult adminDeactivated = doPatch("/api/superadmin/admins/" + adminId + "/status",
                superToken, Map.of("status", "INACTIVE"), 200);
        assertThat(adminDeactivated.data().get("status").asText()).isEqualTo("INACTIVE");
        ApiResult inactiveLogin = doPost("/api/auth/login", null,
                Map.of("email", "priya@abc.edu", "password", "NewPass@1234"), 403);
        assertThat(inactiveLogin.body().get("message").asText()).containsIgnoringCase("account is inactive");

        doPatch("/api/superadmin/admins/" + adminId + "/status", superToken, Map.of("status", "ACTIVE"), 200);
        doGet("/api/auth/me", adminToken3, 200);

        // ---- Reset administrator password (generated) ----
        ApiResult reset = doPost("/api/superadmin/admins/" + adminId + "/reset-password", superToken, null, 200);
        String resetPassword = reset.data().get("temporaryPassword").asText();
        assertThat(resetPassword).hasSize(12);
        assertThat(reset.data().get("email").asText()).isEqualTo("priya@abc.edu");

        doPost("/api/auth/login", null, Map.of("email", "priya@abc.edu", "password", "NewPass@1234"), 401);
        ApiResult loginWithReset = doPost("/api/auth/login", null,
                Map.of("email", "priya@abc.edu", "password", resetPassword), 200);
        String adminToken4 = loginWithReset.data().get("accessToken").asText();
        String adminRefresh4 = loginWithReset.data().get("refreshToken").asText();
        doGet("/api/auth/me", adminToken4, 200);

        // ---- Reset administrator password (explicit) ----
        ApiResult explicitReset = doPost("/api/superadmin/admins/" + adminId + "/reset-password",
                superToken, Map.of("newPassword", "Chosen@Pass1"), 200);
        assertThat(explicitReset.data().hasNonNull("temporaryPassword")).isFalse();
        doPost("/api/auth/refresh", null, Map.of("refreshToken", adminRefresh4), 401);
        doPost("/api/auth/login", null, Map.of("email", "priya@abc.edu", "password", resetPassword), 401);
        assertThat(login("priya@abc.edu", "Chosen@Pass1")).isNotBlank();

        // ---- Platform dashboard and activity logs ----
        ApiResult dashboard = doGet("/api/superadmin/dashboard", superToken, 200);
        assertThat(dashboard.data().get("totalColleges").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.data().get("activeColleges").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.data().get("totalAdmins").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.data().get("activeAdmins").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(dashboard.data().get("recentColleges").isArray()).isTrue();
        assertThat(dashboard.data().get("recentColleges").size()).isGreaterThanOrEqualTo(1);

        ApiResult logs = doGet("/api/superadmin/activity-logs?action=college_created", superToken, 200);
        assertThat(logs.data().get("totalElements").asLong()).isGreaterThanOrEqualTo(1);
        assertThat(logs.data().get("content").get(0).get("action").asText()).isEqualTo("COLLEGE_CREATED");

        ApiResult collegeLogs = doGet("/api/superadmin/activity-logs?collegeId=" + collegeId, superToken, 200);
        assertThat(collegeLogs.data().get("totalElements").asLong()).isGreaterThanOrEqualTo(1);

        // ---- Soft delete college ----
        doDelete("/api/superadmin/colleges/" + collegeId, superToken, 200);
        doGet("/api/superadmin/colleges/" + collegeId, superToken, 404);
        doDelete("/api/superadmin/colleges/" + collegeId, superToken, 404);
    }

    @Test
    void collegeAdminCannotCallSuperAdminApis() throws Exception {
        String superToken = loginSuperAdmin();
        ApiResult college = createCollege(superToken, "role-col", "Role College", "role@col.edu");
        UUID collegeId = uuid(college.data(), "id");
        String adminToken = createAndLoginCollegeAdmin(superToken, collegeId, "role-admin@col.edu");

        ApiResult dashboard = doGet("/api/superadmin/dashboard", adminToken, 403);
        assertThat(dashboard.body().get("success").asBoolean()).isFalse();
        assertThat(dashboard.body().get("data").isNull()).isTrue();

        doGet("/api/superadmin/colleges", adminToken, 403);
        doPost("/api/superadmin/colleges", adminToken,
                Map.of("name", "Forged College", "code", "FORGED", "email", "forged@col.edu"), 403);
        doPatch("/api/superadmin/colleges/" + collegeId + "/status", adminToken, Map.of("status", "INACTIVE"), 403);
        doPost("/api/superadmin/admins", adminToken, Map.of(
                "collegeId", collegeId.toString(), "fullName", "Forged Admin", "email", "forged-admin@col.edu",
                "password", "Admin@12345"), 403);
        doGet("/api/superadmin/activity-logs", adminToken, 403);
    }
}
