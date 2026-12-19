package org.gamifiedtodo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import java.net.http.HttpResponse;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.jmx.enabled=true")
@ActiveProfiles("test")
class PlatformBootstrapIntegrationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void ac001AndAc003FlywayCreatesOnlyTechnicalEventTableAndReadinessIsSafe() throws Exception {
        Set<String> tables = jdbcTemplate.queryForList(
                        "SELECT table_name FROM information_schema.tables "
                                + "WHERE table_schema = 'public' AND table_type = 'BASE TABLE'",
                        String.class)
                .stream()
                .filter(name -> !name.equals("flyway_schema_history"))
                .collect(Collectors.toSet());

        assertThat(tables).containsExactly("event_publication");
        assertThat(jdbcTemplate.queryForList(
                        "SELECT column_name FROM information_schema.columns "
                                + "WHERE table_schema = 'public' AND table_name = 'event_publication'",
                        String.class))
                .containsExactlyInAnyOrder(
                        "id",
                        "listener_id",
                        "event_type",
                        "serialized_event",
                        "publication_date",
                        "completion_date",
                        "status",
                        "completion_attempts",
                        "last_resubmission_date");
        assertThat(jdbcTemplate.queryForList(
                        "SELECT indexname FROM pg_indexes "
                                + "WHERE schemaname = 'public' AND tablename = 'event_publication'",
                        String.class))
                .contains(
                        "event_publication_pkey",
                        "event_publication_serialized_event_hash_idx",
                        "event_publication_by_completion_date_idx");

        HttpResponse<String> response = HttpTestClient.get(url("/actuator/health"));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("{\"status\":\"UP\"}");

        HttpResponse<String> liveness = HttpTestClient.get(url("/api/v1/health"));
        assertThat(liveness.statusCode()).isEqualTo(200);
        assertThat(liveness.body()).isEqualTo("{\"status\":\"UP\",\"service\":\"gamified-to-do\"}");
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }
}
