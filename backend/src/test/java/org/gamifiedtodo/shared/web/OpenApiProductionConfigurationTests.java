package org.gamifiedtodo.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.gamifiedtodo.HttpTestClient;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.jmx.enabled=true",
            "spring.flyway.enabled=false",
            "spring.datasource.url=jdbc:postgresql://${DB_HOST}:${DB_PORT}/${DB_NAME}",
            "APP_ALLOWED_ORIGINS=http://localhost:5173"
        })
@ActiveProfiles("prod")
class OpenApiProductionConfigurationTests {

    @LocalServerPort
    private int port;

    @Test
    void ac005OpenApiIsDeniedWithProblemDetailWhenDisabled() throws Exception {
        HttpResponse<String> response = HttpTestClient.get("http://localhost:" + port + "/v3/api-docs");

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
        assertThat(response.body())
                .contains("Acesso negado", "\"status\":403", "\"detail\"");

        HttpResponse<String> swagger = HttpTestClient.get("http://localhost:" + port + "/swagger-ui.html");
        assertThat(swagger.statusCode()).isEqualTo(403);
        assertThat(swagger.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
    }
}
