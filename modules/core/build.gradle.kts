import java.nio.file.Files
import kotlin.io.path.invariantSeparatorsPathString

plugins {
    `java-library`
    alias(libs.plugins.spotbugs)
    alias(libs.plugins.test.logger)
    `maven-publish`
    signing
}

base {
    archivesName.set("prince-of-space-core")
}

dependencies {
    api(libs.jspecify)
    api(libs.slf4j.api)
    implementation(libs.javaparser.core)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.junit.jupiter.params)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
    testImplementation(libs.archunit.junit5)
    testImplementation(libs.jqwik)
    testCompileOnly(libs.spotbugs.annotations)
}

tasks.withType<Javadoc>().configureEach {
    isFailOnError = false
}

val showroomScenarios = rootProject.layout.projectDirectory.dir("examples/scenarios")

tasks.test {
    useJUnitPlatform {
        excludeTags("eval")
    }
    finalizedBy(tasks.jacocoTestReport)
    // RegenerateShowroomGoldens rewrites expected files, so that run must execute rather than be reused.
    val regenerate = providers.environmentVariable("REGENERATE_SHOWROOM").orElse("false").get().toBoolean()
    inputs.property("regenerateShowroom", regenerate)
    outputs.upToDateWhen { !regenerate }
    outputs.doNotCacheIf("REGENERATE_SHOWROOM rewrites expected files") { regenerate }
}

/** Lists every symbolic link under a directory with its target. */
abstract class SymbolicLinks : ValueSource<List<String>, SymbolicLinks.Parameters> {
    interface Parameters : ValueSourceParameters {
        val directory: DirectoryProperty
    }

    override fun obtain(): List<String> {
        val root = parameters.directory.get().asFile.toPath()
        return Files.walk(root).use { paths ->
            paths.filter(Files::isSymbolicLink)
                .map { link ->
                    val target = Files.readSymbolicLink(link)
                    "${root.relativize(link).invariantSeparatorsPathString} -> ${target.invariantSeparatorsPathString}"
                }
                .sorted()
                .toList()
        }
    }
}

// Tests read the scenarios from disk, so editing one must rerun them.
tasks.withType<Test>().configureEach {
    inputs.dir(showroomScenarios).withPathSensitivity(PathSensitivity.RELATIVE)
    // Gradle reads through links, so a link replaced by a copy of its target leaves the input above unchanged.
    inputs.property(
        "showroomLinks",
        providers.of(SymbolicLinks::class) { parameters.directory.set(showroomScenarios) },
    )
}

fun envProvider(name: String) = providers.environmentVariable(name).orElse("")

val evalTest by tasks.registering(Test::class) {
    description = "Runs the real-world evaluation harness (requires PRINCE_EVAL_ROOTS to be set)."
    group = "verification"
    useJUnitPlatform {
        includeTags("eval")
    }
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    // environment(name, Object) does not unwrap Gradle providers (they stringify and break CI).
    environment("PRINCE_EVAL_ROOTS", envProvider("PRINCE_EVAL_ROOTS").get())
    environment("PRINCE_EVAL_REPORT_DIR", envProvider("PRINCE_EVAL_REPORT_DIR").get())
    environment("PRINCE_EVAL_REPORT_SLUG", envProvider("PRINCE_EVAL_REPORT_SLUG").get())
    environment("PRINCE_EVAL_LINE_LENGTH", envProvider("PRINCE_EVAL_LINE_LENGTH").get())
    environment("PRINCE_EVAL_WRAP_STYLE", envProvider("PRINCE_EVAL_WRAP_STYLE").get())
    environment("PRINCE_EVAL_MAX_OVER_LONG_SAMPLES", envProvider("PRINCE_EVAL_MAX_OVER_LONG_SAMPLES").get())
    environment("MAX_OVER_LONG_LINE_SAMPLES", envProvider("MAX_OVER_LONG_LINE_SAMPLES").get())
    environment("PRINCE_EVAL_SKIP_SECOND_FORMAT", envProvider("PRINCE_EVAL_SKIP_SECOND_FORMAT").get())
    // Heap for the forked test worker only (Gradle daemon is separate). Override with PRINCE_EVAL_MAX_HEAP
    // if the default is too small for the corpus; PRINCE_EVAL_SKIP_SECOND_FORMAT=true also reduces use.
    maxHeapSize =
        envProvider("PRINCE_EVAL_MAX_HEAP").map { v -> if (v.isBlank()) "1g" else v }.get()
    jvmArgs("-XX:+UseG1GC")
    extensions.configure<JacocoTaskExtension> {
        isEnabled = false
    }
    dependsOn(tasks.testClasses)
}

tasks.register<Test>("showroomGoldenTest") {
    group = "verification"
    description =
        "Assert Formatter output matches the expected files under examples/scenarios"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("showroom-golden")
    }
    dependsOn(tasks.testClasses)
}

tasks.register<JavaExec>("composeShowroomViews") {
    group = "documentation"
    description = "Join the per-scenario files into one per Java version of the comparison page and output, under build/showroom-views."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.princeofspace.ComposeShowroomViews")
    dependsOn(tasks.testClasses)
    val views = rootProject.layout.buildDirectory.dir("showroom-views")
    inputs.dir(showroomScenarios).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(views)
    args(showroomScenarios.asFile.path, views.get().asFile.path)
    // A removed level or scenario must not survive in an earlier build's views.
    val files = objects.newInstance<ViewCleaner>().fileSystem
    doFirst { files.delete { delete(views) } }
}

tasks.register<JavaExec>("splitShowroomViews") {
    group = "documentation"
    description = "Cut the whole files behind the comparison page into one block per scenario, under build/showroom-blocks."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.princeofspace.SplitShowroomViews")
    dependsOn("composeShowroomViews", ":external-compare:regenerateExternalCompareOutputs", tasks.testClasses)
    val views = rootProject.layout.buildDirectory.dir("showroom-views")
    val external = rootProject.layout.projectDirectory.dir("modules/external-compare/build/external-outputs")
    val blocks = rootProject.layout.buildDirectory.dir("showroom-blocks")
    inputs.dir(showroomScenarios).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(views).withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.dir(external).withPathSensitivity(PathSensitivity.RELATIVE)
    outputs.dir(blocks)
    args(showroomScenarios.asFile.path, views.get().asFile.path, external.asFile.path, blocks.get().asFile.path)
    // As for the views: a removed scenario must not survive in an earlier build's blocks.
    val files = objects.newInstance<ViewCleaner>().fileSystem
    doFirst { files.delete { delete(blocks) } }
}

interface ViewCleaner {
    @get:Inject
    val fileSystem: FileSystemOperations
}

tasks.register<JavaExec>("writeGolden") {
    group = "verification"
    description = "Regenerate matrix/sample/Expected.wide_balanced.java from matrix/sample/Before.java"
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.princeofspace.WriteGolden")
}

tasks.register<JavaExec>("generateMatrixGoldens") {
    group = "verification"
    description = "Regenerate src/test/resources/matrix/<use-case>/ golden files"
    // Use main runtime + compiled test classes only (not test runtimeClasspath) so this task does not depend on
    // processTestResources; then processTestResources can run after goldens are written in the same build.
    classpath = sourceSets["main"].runtimeClasspath + sourceSets["test"].output.classesDirs
    mainClass.set("io.princeofspace.GenerateMatrixGoldens")
    workingDir = projectDir
    dependsOn(tasks.compileJava, tasks.compileTestJava)
}

tasks.register<JavaExec>("widthMeasurementBenchmark") {
    group = "verification"
    description =
        "Runs the local A/B harness for wide-node width measurement (timings and output digests); " +
            "arguments come from -PwidthBenchmarkArgs, for example \"bench --out build/width-bench.txt\"."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("io.princeofspace.WidthMeasurementBenchmark")
    workingDir = rootProject.projectDir
    maxHeapSize = "2g"
    // A provider keeps the arguments compatible with the configuration cache.
    val benchmarkArgs = providers.gradleProperty("widthBenchmarkArgs").orElse("")
    argumentProviders.add { benchmarkArgs.get().split(Regex("\\s+")).filter { it.isNotBlank() } }
    dependsOn(tasks.testClasses)
}

tasks.processTestResources {
    mustRunAfter(tasks.named("generateMatrixGoldens"))
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal(0.85)
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

spotbugs {
    ignoreFailures.set(false)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            // groupId/version come from project (root subprojects convention). Only artifactId
            // defaults to project.name ("core"); override so it matches archivesName / README.
            artifactId = "prince-of-space-core"
            from(components["java"])
            pom {
                name.set("prince-of-space-core")
                description.set("Deterministic Java source formatter (core library)")
                url.set("https://github.com/space-format/prince-of-space")
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
                developers {
                    developer {
                        id.set("prince-of-space")
                        name.set("prince-of-space contributors")
                    }
                }
                scm {
                    connection.set("scm:git:https://github.com/space-format/prince-of-space.git")
                    developerConnection.set("scm:git:ssh://git@github.com/space-format/prince-of-space.git")
                    url.set("https://github.com/space-format/prince-of-space")
                }
            }
        }
    }
}

signing {
    val key = providers.environmentVariable("GPG_PRIVATE_KEY").orNull
    val pass = providers.environmentVariable("GPG_PASSPHRASE").orNull
    if (!key.isNullOrBlank() && !pass.isNullOrBlank()) {
        useInMemoryPgpKeys(key, pass)
    }
    isRequired = !key.isNullOrBlank()
    sign(publishing.publications["maven"])
}
