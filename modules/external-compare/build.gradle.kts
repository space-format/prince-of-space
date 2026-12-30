import com.diffplug.gradle.spotless.JavaExtension
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Sync
import org.gradle.kotlin.dsl.getByType

plugins {
    alias(libs.plugins.spotless)
}

// Resolve npm package versions by key (avoids kotlin-dsl / Spotless name collisions on "prettier").
val npmPrettierVersion: String =
    extensions.getByType<VersionCatalogsExtension>().named("libs").findVersion("npm-prettier").get().requiredVersion
val npmPrettierPluginJavaVersion: String =
    extensions.getByType<VersionCatalogsExtension>().named("libs").findVersion("npm-prettier-plugin-java").get().requiredVersion

val externalWorkDir = layout.buildDirectory.dir("external-compare-work")
val javaLevels: List<String> =
    rootProject.layout.projectDirectory.dir("examples/scenarios").asFile
        .listFiles { file -> file.isDirectory }!!
        .map { it.name }
        .sorted()
val showroomViews = rootProject.layout.buildDirectory.dir("showroom-views")
val outputFormatters = listOf("google-java-format", "eclipse", "palantir-aosp", "prettier")

val prepareExternalCompareWork by tasks.registering(Sync::class) {
    description = "Stage FormatterShowcase inputs per Java level for each external Spotless formatter."
    group = "documentation"
    dependsOn(":core:composeShowroomViews")
    into(externalWorkDir)
    outputFormatters.forEach { fmt ->
        javaLevels.forEach { level ->
            from(showroomViews.map { it.file("$level/FormatterShowcase.java") }) {
                into("$fmt/$level")
            }
        }
    }
}

spotless {
    setEnforceCheck(false)

    format("compareGoogleJavaFormat", JavaExtension::class.java) {
        target(
            fileTree(layout.buildDirectory.dir("external-compare-work/google-java-format")) {
                include("**/*.java")
            },
        )
        googleJavaFormat(libs.versions.google.java.format.spotless.get()).aosp()
    }
    format("compareEclipse", JavaExtension::class.java) {
        target(
            fileTree(layout.buildDirectory.dir("external-compare-work/eclipse")) {
                include("**/*.java")
            },
        )
        eclipse(libs.versions.eclipse.jdt.get())
    }
    format("comparePalantirAosp", JavaExtension::class.java) {
        target(
            fileTree(layout.buildDirectory.dir("external-compare-work/palantir-aosp")) {
                include("**/*.java")
            },
        )
        palantirJavaFormat(libs.versions.palantir.java.format.get()).style("AOSP")
    }
    format("comparePrettier", JavaExtension::class.java) {
        target(
            fileTree(layout.buildDirectory.dir("external-compare-work/prettier")) {
                include("**/*.java")
            },
        )
        val npmPackages: MutableMap<String, String> =
            mutableMapOf(
                "prettier" to npmPrettierVersion,
                "prettier-plugin-java" to npmPrettierPluginJavaVersion,
            )
        prettier(npmPackages).config(
            mapOf<String, Any>(
                "parser" to "java",
                "tabWidth" to 4,
                "plugins" to listOf("prettier-plugin-java"),
            ),
        )
    }
}

afterEvaluate {
    tasks.configureEach {
        if (name.startsWith("spotless")) {
            dependsOn(prepareExternalCompareWork)
        }
    }
    // Every run restages the raw showcase inputs, so the format checks here can only fail. `./gradlew spotlessCheck` at
    // the root selects this task by name, so it must not lead to them; setEnforceCheck(false) only covers `check`.
    tasks.named("spotlessCheck") {
        setDependsOn(emptyList<Any>())
    }
}

val externalOutputsDir = layout.buildDirectory.dir("external-outputs")

val copyExternalCompareOutputs by tasks.registering(Sync::class) {
    description = "Collect formatted external compare outputs under build/external-outputs for compare.html."
    group = "documentation"
    dependsOn("spotlessApply")
    into(externalOutputsDir)
    outputFormatters.forEach { fmt ->
        javaLevels.forEach { lev ->
            from(externalWorkDir.map { it.file("$fmt/$lev/FormatterShowcase.java") }) {
                into(fmt)
                rename { "$lev.java" }
            }
        }
    }
}

tasks.register("regenerateExternalCompareOutputs") {
    group = "documentation"
    description =
        "Run Spotless (Google Java Format, Eclipse JDT, Palantir AOSP, Prettier) on showroom inputs into build/external-outputs."
    dependsOn(copyExternalCompareOutputs)
}
