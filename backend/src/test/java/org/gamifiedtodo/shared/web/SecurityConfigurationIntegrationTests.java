package org.gamifiedtodo.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.gamifiedtodo.HttpTestClient;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jmx.enabled=true")
@ActiveProfiles("test")
class SecurityConfigurationIntegrationTests {

    @LocalServerPort
    private int port;

    @Test
    void ac006CorsAllowsOnlyConfiguredOriginAndRetainsSecurityHeaders() throws Exception {
        HttpResponse<String> allowed = preflight("http://localhost:5173");

        assertThat(allowed.statusCode()).isEqualTo(200);
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Origin").orElse(""))
                .isEqualTo("http://localhost:5173");
        assertThat(allowed.headers().firstValue("Access-Control-Allow-Credentials").orElse(""))
                .isEqualTo("true");
        assertThat(allowed.headers().map().values().stream()
                        .flatMap(List::stream)
                        .collect(Collectors.toList()))
                .doesNotContain("*");

        HttpResponse<String> rejected = preflight("https://untrusted.example");

        assertThat(rejected.headers().firstValue("Access-Control-Allow-Origin")).isEmpty();

        HttpResponse<String> health = HttpTestClient.get(url("/api/v1/health"));
        assertThat(health.headers().firstValue("X-Content-Type-Options").orElse("")).isEqualTo("nosniff");
        assertThat(health.headers().firstValue("X-Frame-Options").orElse("")).isNotBlank();

        HttpResponse<String> denied = HttpTestClient.get(url("/not-allowed"));
        assertThat(denied.statusCode()).isEqualTo(403);
        assertThat(denied.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
    }

    private HttpResponse<String> preflight(String origin) throws Exception {
        return HttpTestClient.send(
                url("/api/v1/health"),
                "OPTIONS",
                Map.of("Origin", origin, "Access-Control-Request-Method", "GET"));
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
