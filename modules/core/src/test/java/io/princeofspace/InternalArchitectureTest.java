package io.princeofspace;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.printer.Printer;
import com.github.javaparser.printer.configuration.PrinterConfiguration;
import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.lang.conditions.ArchConditions.callMethod;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class InternalArchitectureTest {

    /**
     * The formatter's packages: {@code io.princeofspace} and everything below it. A rule that must see only
     * production classes excludes the tests through its own import options.
     */
    private static final String FORMATTER_PACKAGES = "io.princeofspace";

    /**
     * Fully-qualified names of classes allowed to declare {@code public} methods under {@code
     * io.princeofspace.internal}. Align with {@link #internalTypesArePackagePrivateExceptFormattingEngine}
     * ({@code FormattingEngine} is public) plus intentional visitor/context helpers. Nested {@code
     * SilentCloseable} uses JVM nested-class naming ({@code $}).
     */
    private static final Set<String> INTERNAL_PUBLIC_METHOD_OWNER_ALLOWLIST =
            Set.of(
                    "io.princeofspace.internal.FormattingEngine",
                    "io.princeofspace.internal.BraceEnforcer",
                    "io.princeofspace.internal.PrincePrettyPrinterVisitor",
                    "io.princeofspace.internal.LayoutContext",
                    "io.princeofspace.internal.CommentUtils",
                    // The private enum has compiler-generated public values() and valueOf() methods.
                    "io.princeofspace.internal.CommentUtils$GapResult",
                    "io.princeofspace.internal.UnicodeEscapes$DecodedSource",
                    "io.princeofspace.internal.UnicodeEscapes$Ambiguity",
                    "io.princeofspace.internal.LayoutContext$SilentCloseable");

    private static final DescribedPredicate<JavaClass> INTERNAL_PUBLIC_SURFACE_OWNER =
            new DescribedPredicate<>("declared in allowlisted internal public-surface class") {
                @Override
                public boolean test(JavaClass owner) {
                    return INTERNAL_PUBLIC_METHOD_OWNER_ALLOWLIST.contains(owner.getFullName());
                }
            };

    @Test
    void onlyFormatterMayDependOnInternalPackage() {
        noClasses()
                .that()
                .resideOutsideOfPackage("..internal..")
                .and()
                .doNotHaveFullyQualifiedName("io.princeofspace.Formatter")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("io.princeofspace.internal..")
                .check(new ClassFileImporter().importPackages(FORMATTER_PACKAGES));
    }

    @Test
    void internalTypesArePackagePrivateExceptFormattingEngine() {
        classes()
                .that()
                .resideInAnyPackage("io.princeofspace.internal..")
                .and()
                .doNotHaveSimpleName("FormattingEngine")
                .should()
                .notBePublic()
                .check(new ClassFileImporter().importPackages(FORMATTER_PACKAGES));
    }

    /**
     * {@code WidthMeasurer.sourceWidth} gives the text of JavaParser's default printer configuration, which
     * {@code Node.toString()} gives only while no other printer is installed on the node's compilation unit.
     * Installing one, or asking for the text in another configuration, would put measured widths out of step
     * with printed text.
     */
    @Test
    void formatterNeverReplacesTheStockPrinterOfATree() {
        noClasses()
                .should(callMethod(CompilationUnit.class, "printer", Printer.class))
                .orShould(callMethod(Node.class, "toString", PrinterConfiguration.class))
                .check(new ClassFileImporter()
                        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                        .importPackages(FORMATTER_PACKAGES));
    }

    @Test
    void publicMethodsInInternalPackageAreAllowlisted() {
        methods()
                .that()
                .areDeclaredInClassesThat()
                .resideInAnyPackage("io.princeofspace.internal..")
                .and()
                .arePublic()
                .and()
                .areDeclaredInClassesThat(not(INTERNAL_PUBLIC_SURFACE_OWNER))
                .should()
                .notBePublic()
                .allowEmptyShould(true)
                .check(new ClassFileImporter().importPackages(FORMATTER_PACKAGES));
    }
}
