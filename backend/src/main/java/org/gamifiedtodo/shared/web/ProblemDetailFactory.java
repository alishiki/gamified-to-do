package org.gamifiedtodo.shared.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

@Component
public class ProblemDetailFactory {

    public ProblemDetail create(HttpStatus status, String instance) {
        String slug = status.name().toLowerCase().replace('_', '-');
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detailFor(status));
        problem.setType(URI.create("https://gamified-to-do.example/problems/" + slug));
        problem.setTitle(titleFor(status));
        problem.setInstance(URI.create(instance));
        return problem;
    }

    private String titleFor(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "Requisição inválida";
            case FORBIDDEN -> "Acesso negado";
            case NOT_FOUND -> "Não encontrado";
            case SERVICE_UNAVAILABLE -> "Serviço indisponível";
            default -> "Erro interno";
        };
    }

    private String detailFor(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> "A requisição contém valores inválidos.";
            case FORBIDDEN -> "O acesso à rota solicitada não é permitido.";
            case NOT_FOUND -> "A rota ou o recurso solicitado não foi encontrado.";
            case SERVICE_UNAVAILABLE -> "A aplicação não está pronta para atender solicitações.";
            default -> "Ocorreu um erro inesperado.";
        };
    }
}
