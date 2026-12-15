package com.tagsflow.backend;

import com.tagsflow.negative.modulith.NegativeModulithRoot;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.core.Violations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModulithBoundaryNegativeTest {

    @Test
    void rejectsForbiddenCrossModuleInternalAccess() {
        ApplicationModules negativeModules = ApplicationModules.of(
            NegativeModulithRoot.class,
            ImportOption.Predefined.ONLY_INCLUDE_TESTS
        );

        assertThat(negativeModules.getModuleByName("alpha")).isPresent();
        assertThat(negativeModules.getModuleByName("beta")).isPresent();

        assertThatThrownBy(negativeModules::verify)
            .isInstanceOf(Violations.class)
            .hasMessageContaining("Module 'alpha'")
            .hasMessageContaining("module 'beta'")
            .hasMessageContaining("AlphaViolator")
            .hasMessageContaining("BetaInternalAdapter");
    }
}
