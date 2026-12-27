package io.papertrail;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget.MethodCallTarget;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import io.papertrail.shared.RetryOnConflict;
import io.papertrail.workflow.Processes;
import io.papertrail.workflow.TaskInbox;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/** Rules about the structure of the code that nobody has to remember, because the build does. */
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

    @ArchTest
    static final ArchRule actionsOnRunningProcessesAreRepeatable = methods()
            .that(callProcessesThatAlreadyRun())
            .should().beAnnotatedWith(RetryOnConflict.class)
            .because("a background step of the same process may finish at the same moment (ADR-005)");

    private static DescribedPredicate<JavaMethod> callProcessesThatAlreadyRun() {
        return DescribedPredicate.describe("continue a running process", method -> method.getMethodCallsFromSelf().stream()
                .map(JavaMethodCall::getTarget)
                .anyMatch(target -> isMethod(target, Processes.class, "deliver")
                        || isMethod(target, TaskInbox.class, "complete")));
    }

    private static boolean isMethod(MethodCallTarget target, Class<?> owner, String name) {
        return target.getOwner().isEquivalentTo(owner) && target.getName().equals(name);
    }

    @Test
    void modulesOnlyUseEachOthersPublicTypes() {
        ApplicationModules.of(PaperTrailApplication.class).verify();
    }
}
