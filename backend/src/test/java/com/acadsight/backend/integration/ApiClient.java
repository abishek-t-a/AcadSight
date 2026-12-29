package com.acadsight.backend.integration;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A minimal browser: keeps its own cookies (so Secure cookies are sent over the
 * test's plain HTTP) and sends the CSRF header the way the frontend must.
 */
class ApiClient {

    private final HttpClient http = HttpClient.newHttpClient();
    private final String base;
    final Map<String, String> cookies = new LinkedHashMap<>();

    ApiClient(int port) {
        this.base = "http://localhost:" + port;
    }

    HttpResponse<String> get(String path) {
        return send("GET", path, null, false);
    }

    HttpResponse<String> post(String path, String json) {
        return send("POST", path, json, true);
    }

    HttpResponse<String> put(String path, String json) {
        return send("PUT", path, json, true);
    }

    HttpResponse<String> delete(String path) {
        return send("DELETE", path, null, true);
    }

    HttpResponse<String> login(String email, String password) {
        return post("/api/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
    }

    HttpResponse<String> send(String method, String path, String json, boolean csrf, String... headers) {
        if (csrf && !cookies.containsKey("XSRF-TOKEN")) {
            send("GET", "/api/auth/csrf", null, false);
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(base + path))
                .method(method, json == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        if (json != null) {
            request.header("Content-Type", "application/json");
        }
        if (csrf) {
            request.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
        }
        if (headers.length > 0) {
            request.headers(headers);
        }
        if (!cookies.isEmpty()) {
            request.header("Cookie", cookies.entrySet().stream()
                    .map(c -> c.getKey() + "=" + c.getValue()).collect(Collectors.joining("; ")));
        }
        try {
            HttpResponse<String> response = http.send(request.build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            store(response.headers().allValues("set-cookie"));
            return response;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private void store(List<String> setCookies) {
        for (String header : setCookies) {
            String pair = header.split(";", 2)[0];
            int equals = pair.indexOf('=');
            String name = pair.substring(0, equals);
            String value = pair.substring(equals + 1);
            if (value.isEmpty()) {
                cookies.remove(name);
            } else {
                cookies.put(name, value);
            }
        }
    }
}
