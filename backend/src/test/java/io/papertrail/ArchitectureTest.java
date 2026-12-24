package io.papertrail;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

@AnalyzeClasses(packages = "io.papertrail", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule engineIsIsolated = noClasses()
            .that().resideOutsideOfPackages("io.papertrail.workflow..", "..adapter.in.workflow..")
            .should().dependOnClassesThat().resideInAPackage("org.operaton..")
            .because("the process engine must stay replaceable (ADR-001)");

    @ArchTest
    static final ArchRule domainIsPlainJava = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "org.operaton..")
            .because("business rules must be testable without a framework (ADR-002)");

    @Test
    void modulesOnlyUseEachOthersPublicTypes() {
        ApplicationModules.of(PaperTrailApplication.class).verify();
    }
}
