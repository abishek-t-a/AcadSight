package com.acadsight.backend.integration;

import com.acadsight.backend.dto.CreateAdminRequest;
import com.acadsight.backend.service.BootstrapService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Real server, real security filter chain, real session table. No mocked authentication. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class HttpTestBase extends IntegrationTestBase {

    static final String PASSWORD = "password123";

    @Autowired BootstrapService bootstrapService;
    @Value("${local.server.port}") int port;

    ApiClient client() {
        return new ApiClient(port);
    }

    CreateAdminRequest adminRequest(String email) {
        CreateAdminRequest r = new CreateAdminRequest();
        r.setFullName("Admin " + email);
        r.setEmail(email);
        r.setPassword(PASSWORD);
        return r;
    }

    void admin(Long schoolId, String email) {
        bootstrapService.addFirstAdmin(schoolId, adminRequest(email));
        activate(email);
    }

    /** Skips the forced first-login password change for fixtures that are not testing it. */
    void activate(String email) {
        jdbc.update("update users set must_change_password = false where email = ?", email);
    }

    ApiClient signedIn(String email) {
        return signedIn(email, PASSWORD);
    }

    ApiClient signedIn(String email, String password) {
        ApiClient client = client();
        assertStatus(client.login(email, password), 200);
        return client;
    }

    static void assertStatus(HttpResponse<String> response, int expected) {
        assertThat(response.statusCode()).as(response.uri() + " -> " + response.body()).isEqualTo(expected);
    }
}
