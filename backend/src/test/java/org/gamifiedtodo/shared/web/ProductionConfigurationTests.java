package org.gamifiedtodo.shared.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.gamifiedtodo.GamifiedTodoApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.StandardEnvironment;

class ProductionConfigurationTests {

    @Test
    void ac007ProductionContextFailsFastWithoutDatabaseConfiguration() {
        ConfigurableEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        environment.getPropertySources().remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);

        assertThatThrownBy(() -> new SpringApplicationBuilder(GamifiedTodoApplication.class)
                        .environment(environment)
                        .profiles("prod")
                        .properties("server.port=0", "APP_ALLOWED_ORIGINS=http://localhost:5173")
                        .run())
                .hasStackTraceContaining("DB_HOST");
    }
}
