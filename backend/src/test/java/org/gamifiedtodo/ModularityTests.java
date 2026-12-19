package org.gamifiedtodo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTests {

    @Test
    void ac002OfficialModulesExistAndHaveValidBoundaries() {
        ApplicationModules modules = ApplicationModules.of(GamifiedTodoApplication.class);

        for (String moduleName : new String[] {"identity", "tasks", "gamification", "garden", "avatar", "shop"}) {
            assertThat(modules.getModuleByName(moduleName))
                    .as("official module %s exists", moduleName)
                    .isPresent();
        }
        modules.verify();
    }
}
