package com.tagsflow.backend;

import com.tagsflow.negative.purity.clean.domain.CleanDomainValue;
import com.tagsflow.negative.purity.groq.domain.GroqDomainViolation;
import com.tagsflow.negative.purity.http.domain.HttpClientDomainViolation;
import com.tagsflow.negative.purity.jackson2.domain.Jackson2DomainViolation;
import com.tagsflow.negative.purity.jackson3.domain.Jackson3DomainViolation;
import com.tagsflow.negative.purity.jpa.domain.JpaDomainViolation;
import com.tagsflow.negative.purity.keycloak.domain.KeycloakDomainViolation;
import com.tagsflow.negative.purity.postgres.domain.PostgresDomainViolation;
import com.tagsflow.negative.purity.servlet.domain.ServletDomainViolation;
import com.tagsflow.negative.purity.spring.domain.SpringDomainViolation;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DomainPurityNegativeTest {

    @ParameterizedTest(name = "rejects forbidden domain dependency in {0}")
    @ValueSource(classes = {
        SpringDomainViolation.class,
        JpaDomainViolation.class,
        Jackson3DomainViolation.class,
        Jackson2DomainViolation.class,
        ServletDomainViolation.class,
        HttpClientDomainViolation.class,
        PostgresDomainViolation.class,
        KeycloakDomainViolation.class,
        GroqDomainViolation.class
    })
    void rejectsProhibitedFrameworkDependencyInDomainPackage(Class<?> violatingFixture) {
        JavaClasses imported = new ClassFileImporter().importClasses(violatingFixture);

        assertThatThrownBy(() -> DomainPurityRules.domainMustRemainFrameworkFree().check(imported))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining(violatingFixture.getSimpleName());
    }

    @Test
    void allowsPureJavaDomainClass() {
        JavaClasses imported = new ClassFileImporter().importClasses(CleanDomainValue.class);

        assertThatCode(() -> DomainPurityRules.domainMustRemainFrameworkFree().check(imported))
            .doesNotThrowAnyException();
    }
}
