package org.gamifiedtodo.shared.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.Map;
import org.springframework.boot.health.actuate.endpoint.HealthDescriptor;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/actuator")
public class ReadinessController {

    private final HealthEndpoint healthEndpoint;
    private final ProblemDetailFactory problemDetailFactory;

    public ReadinessController(HealthEndpoint healthEndpoint, ProblemDetailFactory problemDetailFactory) {
        this.healthEndpoint = healthEndpoint;
        this.problemDetailFactory = problemDetailFactory;
    }

    @Operation(
            operationId = "getReadinessHealth",
            summary = "Verifica a prontidão da aplicação",
            description = "Consulta a agregação do Actuator sem expor detalhes dos componentes.")
    @ApiResponses({
        @ApiResponse(
                responseCode = "200",
                description = "Aplicação e dependências prontas.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_JSON_VALUE,
                        schema = @Schema(implementation = ReadinessResponse.class))),
        @ApiResponse(
                responseCode = "400",
                description = "A requisição é inválida.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
                responseCode = "403",
                description = "O acesso à rota não está autorizado.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
                responseCode = "404",
                description = "A rota ou recurso solicitado não foi encontrado.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
                responseCode = "500",
                description = "Ocorreu um erro interno.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class))),
        @ApiResponse(
                responseCode = "503",
                description = "A aplicação não está pronta para atender solicitações.",
                content = @Content(
                        mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
                        schema = @Schema(implementation = ProblemDetail.class)))
    })
    @GetMapping("/health")
    public ResponseEntity<?> readiness() {
        return readiness(healthEndpoint.health().getStatus());
    }

    ResponseEntity<?> readiness(Status status) {
        if (Status.UP.equals(status)) {
            return ResponseEntity.ok(Map.of("status", "UP"));
        }
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problemDetailFactory.create(HttpStatus.SERVICE_UNAVAILABLE, "/actuator/health"));
    }

    private record ReadinessResponse(String status) {}
}
