package pl.koziolekweb.redicer;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption.DoNotIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** The boundaries between the packages of the library. */
@AnalyzeClasses(packages = ArchitectureTest.ROOT, importOptions = DoNotIncludeTests.class)
class ArchitectureTest {

    static final String ROOT = "pl.koziolekweb.redicer";

    /** The root package is the entry point; the other packages must not know about it. */
    @ArchTest
    final ArchRule packagesDependOnlyDownwards =
            layeredArchitecture()
                    .consideringOnlyDependenciesInLayers()
                    .layer("api")
                    .definedBy(ROOT)
                    .layer("dice")
                    .definedBy(ROOT + ".dice..")
                    .layer("random")
                    .definedBy(ROOT + ".random..")
                    .layer("result")
                    .definedBy(ROOT + ".result..")
                    .layer("internal")
                    .definedBy(ROOT + ".internal..")
                    .whereLayer("api")
                    .mayNotBeAccessedByAnyLayer()
                    .whereLayer("dice")
                    .mayOnlyBeAccessedByLayers("api", "result", "internal")
                    .whereLayer("random")
                    .mayOnlyBeAccessedByLayers("api")
                    .whereLayer("result")
                    .mayOnlyBeAccessedByLayers("api")
                    .whereLayer("internal")
                    .mayOnlyBeAccessedByLayers("api")
                    .ensureAllClassesAreContainedInArchitecture();

    @ArchTest
    final ArchRule packagesAreFreeOfCycles =
            slices().matching(ROOT + ".(*)..").should().beFreeOfCycles();
}
