package org.gamifiedtodo.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpResponse;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.gamifiedtodo.HttpTestClient;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jmx.enabled=true")
@ActiveProfiles("test")
class OpenApiIntegrationTests {

    @LocalServerPort
    private int port;

    @Test
    void ac005OpenApiDocumentsHealthAndProblemResponses() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(url("/v3/api-docs"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
        JsonNode document = new ObjectMapper().readTree(response.body());

        JsonNode readiness = document.path("paths").path("/actuator/health").path("get").path("responses");
        JsonNode liveness = document.path("paths").path("/api/v1/health").path("get").path("responses");
        assertProblemResponses(readiness, "400", "403", "404", "500", "503");
        assertProblemResponses(liveness, "400", "403", "404", "500");

        JsonNode problemSchema = document.path("components").path("schemas").path("ProblemDetail");
        Set<String> fields = new HashSet<>();
        problemSchema.path("properties").fieldNames().forEachRemaining(fields::add);
        assertThat(fields).contains("type", "title", "status", "detail", "instance");
        assertThat(readiness.path("503").path("description").asText())
                .isEqualTo("A aplicação não está pronta para atender solicitações.");
    }

    private void assertProblemResponses(JsonNode responses, String... codes) {
        for (String code : codes) {
            JsonNode media = responses.path(code).path("content").path("application/problem+json");
            assertThat(media.isMissingNode())
                    .as("OpenAPI response %s must describe RFC 9457", code)
                    .isFalse();
            assertThat(media.path("schema").path("$ref").asText())
                    .isEqualTo("#/components/schemas/ProblemDetail");
        }
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
