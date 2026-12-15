package com.tagsflow.backend;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

final class DomainPurityRules {

    static final String DOMAIN_PACKAGE_IDENTIFIER = "..domain..";

    static final String[] PROHIBITED_DOMAIN_PACKAGES = {
        "org.springframework..",
        "jakarta.persistence..",
        "tools.jackson..",
        "com.fasterxml.jackson..",
        "jakarta.servlet..",
        "java.net.http..",
        "org.postgresql..",
        "org.keycloak..",
        "..groq.."
    };

    private DomainPurityRules() {
    }

    static ArchRule domainMustRemainFrameworkFree() {
        return noClasses()
            .that().resideInAPackage(DOMAIN_PACKAGE_IDENTIFIER)
            .should().dependOnClassesThat().resideInAnyPackage(PROHIBITED_DOMAIN_PACKAGES)
            .allowEmptyShould(true)
            .because("Domain packages must remain free of Spring, JPA, Jackson, HTTP, PostgreSQL, Keycloak, and Groq dependencies");
    }
}
