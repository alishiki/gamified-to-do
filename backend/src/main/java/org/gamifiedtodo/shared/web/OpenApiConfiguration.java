package org.gamifiedtodo.shared.web;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {

    @Bean
    OpenAPI gamifiedTodoOpenApi() {
        return new OpenAPI().info(new Info()
                .title("API do Jardim de Tarefas")
                .description("Contrato inicial da API de saúde. O servidor é a fonte autoritativa das regras e dos dados.")
                .version("1.0.0"));
    }
}
