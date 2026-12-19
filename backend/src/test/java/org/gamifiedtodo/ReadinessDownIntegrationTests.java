package org.gamifiedtodo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jmx.enabled=true")
@ActiveProfiles("test")
@Import(ReadinessDownIntegrationTests.DownHealthConfiguration.class)
class ReadinessDownIntegrationTests {

    @LocalServerPort
    private int port;

    @Test
    void ac003HealthEndpointDownReturnsOnlySafeProblemDetails() throws Exception {
        HttpResponse<String> response =
                HttpTestClient.get("http://localhost:" + port + "/actuator/health");

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(response.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/problem+json");
        assertThat(response.body())
                .contains("Serviço indisponível")
                .contains("A aplicação não está pronta para atender solicitações.")
                .doesNotContain("components", "database", "synthetic");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class DownHealthConfiguration {

        @Bean
        HealthIndicator testDownHealthIndicator() {
            return () -> Health.down().build();
        }
    }
}
