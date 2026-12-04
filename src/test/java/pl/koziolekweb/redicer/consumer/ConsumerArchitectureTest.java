package pl.koziolekweb.redicer.consumer;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption.OnlyIncludeTests;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/** Tests of this package show what a user of the library can do. */
@AnalyzeClasses(
        packages = "pl.koziolekweb.redicer.consumer",
        importOptions = OnlyIncludeTests.class)
class ConsumerArchitectureTest {

    @ArchTest
    final ArchRule useOnlyThePublicApi =
            noClasses()
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("pl.koziolekweb.redicer.internal..");
}
