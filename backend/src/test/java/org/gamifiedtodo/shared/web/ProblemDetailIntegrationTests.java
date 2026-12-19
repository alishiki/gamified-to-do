package org.gamifiedtodo.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import static org.mockito.Mockito.mock;

class ProblemDetailIntegrationTests {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TestErrorController())
            .setControllerAdvice(new GlobalExceptionHandler(new ProblemDetailFactory()))
            .build();

    @Test
    void ac003ReadinessDownReturnsSafeProblemDetail() throws Exception {
        ReadinessController controller =
                new ReadinessController(mock(HealthEndpoint.class), new ProblemDetailFactory());
        var response = controller.readiness(Status.DOWN);

        assertThat(response.getStatusCode().value()).isEqualTo(503);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(response.getBody()).isInstanceOf(ProblemDetail.class);
        ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem.getTitle()).isEqualTo("Serviço indisponível");
        assertThat(problem.getDetail())
                .isEqualTo("A aplicação não está pronta para atender solicitações.");
        assertThat(problem.toString()).doesNotContain("components");
    }

    @Test
    void ac004ErrorsUseSafeProblemDetails() throws Exception {
        var badRequest = mockMvc.perform(get("/test/bad-request"))
                .andExpect(status().isBadRequest())
                .andReturn();
        var validationError = mockMvc.perform(get("/test/validation"))
                .andExpect(status().isBadRequest())
                .andReturn();
        var notFound = mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andReturn();
        var internalError = mockMvc.perform(get("/test/internal-error"))
                .andExpect(status().isInternalServerError())
                .andReturn();

        assertProblem(badRequest.getResponse().getContentType(), badRequest.getResponse().getContentAsString());
        assertProblem(
                validationError.getResponse().getContentType(),
                validationError.getResponse().getContentAsString());
        assertProblem(notFound.getResponse().getContentType(), notFound.getResponse().getContentAsString());
        assertProblem(internalError.getResponse().getContentType(), internalError.getResponse().getContentAsString());
    }

    private void assertProblem(String contentType, String body) {
        assertThat(contentType).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(body).contains("\"type\"", "\"title\"", "\"status\"", "\"detail\"", "\"instance\"");
        assertThat(body).doesNotContain("stack trace", "SQLException", "components");
    }

    @RestController
    static class TestErrorController {

        @GetMapping("/test/bad-request")
        void badRequest() {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }

        @GetMapping("/test/validation")
        void validation(@org.springframework.web.bind.annotation.RequestParam String value) {}

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        @GetMapping("/test/internal-error")
        void internalError() {
            throw new IllegalStateException("private implementation detail");
        }
    }
}
