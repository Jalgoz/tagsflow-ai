package com.tagsflow.backend;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.ApplicationModule;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModulithArchitectureTest {

    private static final String ROOT_PACKAGE = "com.tagsflow.backend";
    private static final String SHARED_MODULE = "shared";
    private static final String CONFIGURATION_MODULE = "configuration";
    private static final Set<String> EXPECTED_MODULES = Set.of(
        "identity",
        "workspace",
        "project",
        "workitem",
        "catalog",
        "insights",
        "ai",
        "migration",
        "audit",
        SHARED_MODULE,
        CONFIGURATION_MODULE
    );

    @Test
    void declaresAllElevenModulesWithSharedOpen() {
        ApplicationModules modules = ApplicationModules.of(TagsflowBackendApplication.class);

        Set<String> discoveredNames = modules.stream()
            .map(module -> module.getIdentifier().toString())
            .collect(Collectors.toSet());

        assertThat(discoveredNames)
            .as("All 9 business modules + 2 technical modules must be discovered by Spring Modulith")
            .containsExactlyInAnyOrderElementsOf(EXPECTED_MODULES);

        var sharedModule = modules.getModuleByName(SHARED_MODULE)
            .orElseThrow(() -> new AssertionError("Expected shared module to be present"));
        assertThat(sharedModule.isOpen())
            .as("The shared technical module must be declared as ApplicationModule.Type.OPEN")
            .isTrue();

        for (String moduleName : EXPECTED_MODULES) {
            Class<?> packageInfo = loadPackageInfo(moduleName);
            ApplicationModule annotation = packageInfo.getAnnotation(ApplicationModule.class);
            assertThat(annotation)
                .as("Module %s must declare @ApplicationModule on package-info.java", moduleName)
                .isNotNull();
            if (SHARED_MODULE.equals(moduleName)) {
                assertThat(annotation.type()).isEqualTo(ApplicationModule.Type.OPEN);
            } else {
                assertThat(annotation.type()).isEqualTo(ApplicationModule.Type.CLOSED);
            }
        }
    }

    @Test
    void verifiesModulithBoundaries() {
        ApplicationModules modules = ApplicationModules.of(TagsflowBackendApplication.class);
        modules.verify();
    }

    @Test
    void enforcesDomainPurityAcrossProductionClasses() {
        JavaClasses productionClasses = importProductionClasses();
        DomainPurityRules.domainMustRemainFrameworkFree().check(productionClasses);
    }

    @Test
    void containsNoPrematureBusinessEntitiesEndpointsOrMigrations() throws IOException {
        JavaClasses productionClasses = importProductionClasses();

        noClasses()
            .that().resideInAPackage(ROOT_PACKAGE + "..")
            .should().beAnnotatedWith(Entity.class)
            .orShould().beAnnotatedWith(RestController.class)
            .orShould().beAnnotatedWith(Controller.class)
            .allowEmptyShould(true)
            .because("Phase 2 foundation must not introduce business JPA entities or REST controllers")
            .check(productionClasses);

        Path migrationsDir = Path.of("src", "main", "resources", "db", "migration");
        if (Files.exists(migrationsDir)) {
            try (Stream<Path> files = Files.walk(migrationsDir)) {
                List<Path> sqlFiles = files
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".sql"))
                    .toList();
                assertThat(sqlFiles)
                    .as("Phase 2 foundation must not contain business Flyway SQL migrations in src/main")
                    .isEmpty();
            }
        }
    }

    @Test
    void excludesH2DriverFromClasspath() {
        assertThatThrownBy(() -> Class.forName("org.h2.Driver"))
            .isInstanceOf(ClassNotFoundException.class);
    }

    private static JavaClasses importProductionClasses() {
        return new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(ROOT_PACKAGE);
    }

    private static Class<?> loadPackageInfo(String moduleName) {
        String className = ROOT_PACKAGE + "." + moduleName + ".package-info";
        try {
            return Class.forName(className);
        } catch (ClassNotFoundException ex) {
            throw new AssertionError("Missing package-info.java with runtime @ApplicationModule for module: " + moduleName, ex);
        }
    }
}
