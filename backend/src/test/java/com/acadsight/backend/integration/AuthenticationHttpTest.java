package com.acadsight.backend.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationHttpTest extends HttpTestBase {

    static final String ADMIN = "admin@abc.test";
    Long s;

    @BeforeEach
    void fixture() {
        s = school("ABC School");
        admin(s, ADMIN);
    }

    @Test
    void loginIssuesAHardenedSessionCookieAndExposesNoSecrets() {
        ApiClient client = client();
        HttpResponse<String> login = client.login("  ADMIN@abc.test ", PASSWORD);

        assertStatus(login, 200);
        assertThat(login.body()).doesNotContain("password123").doesNotContain("passwordHash")
                .doesNotContain("pbkdf2");
        String cookie = login.headers().allValues("set-cookie").stream()
                .filter(c -> c.startsWith("SESSION=")).findFirst().orElseThrow();
        assertThat(cookie).contains("HttpOnly").contains("Secure").contains("SameSite=Lax");
        assertStatus(client.get("/api/auth/me"), 200);
        assertThat(count("spring_session")).isEqualTo(1);
    }

    @Test
    void wrongPasswordUnknownEmailAndInactiveAccountLookTheSame() {
        teacher(s, "gone@abc.test");
        jdbc.update("update users set active = false where email = 'gone@abc.test'");

        HttpResponse<String> wrong = client().login(ADMIN, "not-the-password");
        HttpResponse<String> unknown = client().login("nobody@abc.test", PASSWORD);
        HttpResponse<String> inactive = client().login("gone@abc.test", PASSWORD);

        for (HttpResponse<String> response : java.util.List.of(wrong, unknown, inactive)) {
            assertStatus(response, 401);
            assertThat(JsonPath.<String>read(response.body(), "$.detail")).isEqualTo("Invalid email or password.");
        }
        assertThat(count("spring_session")).isZero();
    }

    @Test
    void anonymousCallersAreRejectedWithoutCreatingSessions() {
        ApiClient anonymous = client();
        assertStatus(anonymous.get("/api/auth/me"), 401);
        assertStatus(anonymous.get("/api/schools"), 401);
        assertStatus(anonymous.get("/api/health"), 200);
        assertThat(count("spring_session")).isZero();
    }

    @Test
    void stateChangingRequestsNeedAValidCsrfToken() {
        assertStatus(client().send("POST", "/api/auth/login",
                "{\"email\":\"" + ADMIN + "\",\"password\":\"" + PASSWORD + "\"}", false), 403);

        ApiClient admin = signedIn(ADMIN);
        String url = "/api/schools/" + s + "/subjects";
        assertStatus(admin.send("POST", url, "{\"name\":\"Maths\"}", false), 403);
        admin.get("/api/auth/csrf");
        String real = admin.cookies.put("XSRF-TOKEN", "forged");
        assertStatus(admin.send("POST", url, "{\"name\":\"Maths\"}", false, "X-XSRF-TOKEN", real), 403);
        admin.cookies.put("XSRF-TOKEN", real);
        assertStatus(admin.post(url, "{\"name\":\"Maths\"}"), 201);
    }

    @Test
    void logoutEndsOnlyThisSession() {
        ApiClient laptop = signedIn(ADMIN);
        ApiClient phone = signedIn(ADMIN);

        assertStatus(laptop.post("/api/auth/logout", null), 204);

        assertStatus(laptop.get("/api/auth/me"), 401);
        assertStatus(phone.get("/api/auth/me"), 200);
    }

    @Test
    void sessionExpiresAfterAnHourOfInactivityAndActivityExtendsIt() {
        ApiClient client = signedIn(ADMIN);

        idle(59 * 60);
        assertStatus(client.get("/api/auth/me"), 200);
        idle(59 * 60);
        assertStatus(client.get("/api/auth/me"), 200);

        idle(61 * 60);
        assertStatus(client.get("/api/auth/me"), 401);
    }

    private void idle(int seconds) {
        long millis = seconds * 1000L;
        jdbc.update("update spring_session set last_access_time = last_access_time - ?, "
                + "expiry_time = expiry_time - ?", millis, millis);
    }

    @Test
    void temporaryPasswordMustBeReplacedBeforeAnythingElse() {
        teacher(s, "new@abc.test");
        ApiClient first = signedIn("new@abc.test");
        ApiClient other = signedIn("new@abc.test");

        assertStatus(first.get("/api/schools/" + s), 403);
        assertStatus(first.get("/api/auth/me"), 200);
        assertStatus(first.post("/api/auth/password", change("wrong-password", "brand-new-password")), 400);
        assertStatus(first.post("/api/auth/password", change(PASSWORD, PASSWORD)), 400);
        assertStatus(first.post("/api/auth/password", change(PASSWORD, "brand-new-password")), 204);

        assertStatus(first.get("/api/schools/" + s), 200);
        assertStatus(other.get("/api/auth/me"), 401);
        assertStatus(client().login("new@abc.test", PASSWORD), 401);
    }

    @Test
    void longNonEnglishPasswordsAreNeverTruncated() {
        String prefix = "தமிழ்கடவுச்சொல்".repeat(4);
        String password = prefix + "ஒன்று";
        assertThat(prefix.getBytes(java.nio.charset.StandardCharsets.UTF_8).length).isGreaterThan(72);

        ApiClient admin = signedIn(ADMIN);
        assertStatus(admin.post("/api/auth/password", change(PASSWORD, password)), 204);

        assertStatus(client().login(ADMIN, password), 200);
        assertStatus(client().login(ADMIN, prefix + "இரண்டு"), 401);
        assertStatus(client().login(ADMIN, prefix), 401);
    }

    @Test
    void legacyBcryptHashStillWorksAndIsUpgradedOnLogin() {
        jdbc.update("update users set password_hash = ? where email = ?",
                new BCryptPasswordEncoder().encode(PASSWORD), ADMIN);

        ApiClient client = signedIn(ADMIN);

        assertThat(jdbc.queryForObject("select password_hash from users where email = ?", String.class, ADMIN))
                .startsWith("{pbkdf2-v1}");
        assertStatus(client.get("/api/auth/me"), 200);
        assertStatus(client().login(ADMIN, PASSWORD), 200);
    }

    @Test
    void deactivationEndsExistingSessions() {
        teacher(s, "t@abc.test");
        activate("t@abc.test");
        ApiClient teacher = signedIn("t@abc.test");
        ApiClient admin = signedIn(ADMIN);
        Long teacherId = jdbc.queryForObject("select id from teacher_profiles", Long.class);

        assertStatus(admin.put("/api/schools/" + s + "/teachers/" + teacherId + "/status",
                "{\"active\":false}"), 200);

        assertStatus(teacher.get("/api/auth/me"), 401);
    }

    @Test
    void corsAllowsOnlyTheConfiguredOrigin() {
        HttpResponse<String> allowed = client().send("OPTIONS", "/api/auth/login", null, false,
                "Origin", "http://localhost:5173", "Access-Control-Request-Method", "POST");
        assertStatus(allowed, 200);
        assertThat(allowed.headers().firstValue("access-control-allow-origin")).contains("http://localhost:5173");
        assertThat(allowed.headers().firstValue("access-control-allow-credentials")).contains("true");

        HttpResponse<String> denied = client().send("OPTIONS", "/api/auth/login", null, false,
                "Origin", "http://evil.test", "Access-Control-Request-Method", "POST");
        assertStatus(denied, 403);
        assertThat(denied.headers().firstValue("access-control-allow-origin")).isEmpty();
    }

    private String change(String current, String next) {
        return "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
    }
}
