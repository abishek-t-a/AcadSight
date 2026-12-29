package com.acadsight.backend.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Real controllers, services, database and exception handler; no mocks. */
class HttpErrorHandlingIntegrationTest extends HttpTestBase {

    @Test
    void duplicateNotFoundAndBadInputUseTheSameProblemShape() {
        Long s = school("ABC School");
        admin(s, "admin@abc.test");
        subject(s, "Maths");
        ApiClient admin = signedIn("admin@abc.test");
        String url = "/api/schools/" + s + "/subjects";

        HttpResponse<String> duplicate = admin.post(url, "{\"name\":\"Maths\"}");
        assertStatus(duplicate, 409);
        assertThat(duplicate.headers().firstValue("content-type").orElse("")).contains("application/problem+json");

        HttpResponse<String> missing = admin.get(url + "/999999");
        assertStatus(missing, 404);
        assertThat(JsonPath.<String>read(missing.body(), "$.title")).isEqualTo("Resource not found");

        HttpResponse<String> broken = admin.post(url, "{broken");
        assertStatus(broken, 400);
        assertThat(broken.headers().firstValue("content-type").orElse("")).contains("application/problem+json");
    }
}
