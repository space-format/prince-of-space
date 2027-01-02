import java.io.File
import java.nio.charset.StandardCharsets

import io.princeofspace.gradle.PublishedCoordinates
import io.princeofspace.gradle.RelocationPomStager
import io.princeofspace.gradle.SpringBenchmarkReadmeInsert
import io.princeofspace.gradle.StagedPublicationGuard

import net.ltgt.gradle.errorprone.CheckSeverity
import org.gradle.api.tasks.testing.Test
import net.ltgt.gradle.errorprone.errorprone

buildscript {
    dependencies {
        constraints {
            // Raises the version the Python plugin (ru.vyarus.use-python) brings in through Testcontainers.
            // Remove once the Python plugin resolves commons-compress 1.28.0 or newer by itself.
            classpath(libs.commons.compress)
        }
    }
}

plugins {
    alias(libs.plugins.errorprone) apply false
    alias(libs.plugins.use.python)
    alias(libs.plugins.spotless)
    alias(libs.plugins.test.logger)
}

subprojects {
    group = rootProject.group
    version = rootProject.version

    pluginManager.withPlugin("java") {
        apply(plugin = "com.diffplug.spotless")
        apply(plugin = "checkstyle")
        apply(plugin = "net.ltgt.errorprone")
        apply(plugin = "pmd")
        apply(plugin = "jacoco")

        val javaExtension = project.extensions.getByType(JavaPluginExtension::class.java)
        javaExtension.toolchain {
            // Error Prone 2.49+ requires JDK 21+ to run the javac plugin; bytecode stays Java 17 via `release`.
            languageVersion.set(JavaLanguageVersion.of(21))
        }
        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release.set(17)

            val nullawaySeverity = if (this.name.contains("test", ignoreCase = true)) CheckSeverity.OFF else CheckSeverity.ERROR
            options.errorprone {
                check("NullAway", nullawaySeverity)
                check("VoidUsed", CheckSeverity.OFF)
                check("UnrecognisedJavadocTag", CheckSeverity.OFF)
                option("NullAway:AnnotatedPackages", "io.princeofspace")
            }
        }
        if (project.name in setOf("core", "core-bundled", "spotless", "cli")) {
            logger.lifecycle("${project.name}: enabling javadocs & sources")
            javaExtension.withJavadocJar()
            javaExtension.withSourcesJar()
        }

        dependencies {
            add("errorprone", libs.errorprone.core.get())
            add("errorprone", libs.nullaway.get())
        }

        configure<CheckstyleExtension> {
            // Newer than Gradle's default, for newer versions of Checkstyle's own libraries.
            // Remove once Gradle's default Checkstyle is 14.6.0 or newer.
            toolVersion = libs.versions.checkstyle.get()
            configFile = rootProject.file("config/checkstyle/checkstyle.xml")
        }

        spotless {
            java {
                removeUnusedImports()
                importOrder("", "java|javax", "\\#")
            }
        }

        tasks.withType<Test>().configureEach {
            maxParallelForks =
                providers.gradleProperty("test.maxParallelForks")
                    .map(String::toInt)
                    .orElse(1)
                    .get()
        }
    }

    // Publish all Maven artifacts to a single staging directory so the release workflow
    // can bundle them into a ZIP for Sonatype Central Portal upload.
    pluginManager.withPlugin("maven-publish") {
        configure<PublishingExtension> {
            repositories {
                maven {
                    name = "staging"
                    url = uri(rootProject.layout.buildDirectory.dir(PublishedCoordinates.STAGING_REPOSITORY_DIRECTORY))
                }
            }
        }
    }
}

// Declared in root settings via the Dependency Analysis Gradle Plugin; fails the build on declared-but-unused
// dependencies and similar issues across subprojects (see docs/contributing.md PR checks).
dependencyAnalysis {
  issues {
    all {
      onAny {
        severity("fail")
      }
    }
  }
}

spotless {
    kotlinGradle {
        target("*.gradle.kts", "settings.gradle.kts")
        trimTrailingWhitespace()
        endWithNewline()
        leadingTabsToSpaces(2)
    }
    format("markdown") {
        target("**/*.md")
        targetExclude("_site/**")
        trimTrailingWhitespace()
        endWithNewline()
    }
    format("misc") {
        target(".gitattributes", ".gitignore")
        trimTrailingWhitespace()
        endWithNewline()
    }
}

python {
    requirements.file = "docs/requirements.txt"
}

tasks.register("regenerateExternalCompareOutputs") {
    group = "documentation"
    description =
        "Build external compare outputs under modules/external-compare/build/external-outputs via Spotless (GJF, Eclipse, Palantir, Prettier)."
    dependsOn(":external-compare:regenerateExternalCompareOutputs")
}

val generateCompareHtml by tasks.registering(Exec::class) {
    group = "documentation"
    description = "Build build/compare.html from the showroom scenarios and external formatter outputs."
    dependsOn(":core:splitShowroomViews")
    val scriptFile = layout.projectDirectory.file("scripts/generate-compare.py")
    val blocksDir = layout.buildDirectory.dir("showroom-blocks")
    val outFile = layout.buildDirectory.file("compare.html")
    inputs.file(scriptFile)
    inputs.dir(blocksDir)
    outputs.file(outFile)
    commandLine("python3", "scripts/generate-compare.py")
}

val docsSite = tasks.register<Exec>("docsSite") {
    group = "documentation"
    description = "Build docs site with strict Zensical checks into _site."
    dependsOn("pipInstall")
    inputs.file(layout.projectDirectory.file("mkdocs.yml"))
    inputs.dir(layout.projectDirectory.dir("docs"))
    // Pages include parts of these files.
    inputs.files("README.md", "CHANGELOG.md", "RELEASING.md")
    outputs.dir(layout.projectDirectory.dir("_site"))
    // Zensical's strict build passes with a navigation page that does not exist, a lost or misspelled privacy plugin
    // or a lost site_dir, so the checks after it catch each of those.
    commandLine(
        "sh",
        "-lc",
        """
        set -eu
        rm -rf _site
        ./.gradle/python/bin/zensical build --strict -f mkdocs.yml
        test -f _site/index.html || { echo "_site/index.html is missing" >&2; exit 1; }
        if grep -rhoE '<a href="([^":#]*/)?[^"/:#]*[^"/:#.][^"/:#]*" class="md-(nav|tabs)__link' _site --include='*.html'; then
            echo "a built menu link points at a file that is not a page" >&2
            exit 1
        fi
        if grep -rqE '<link[^>]*//fonts[.](googleapis|gstatic)[.]com' _site --include='*.html'; then
            echo "a built page loads Google fonts: the privacy plugin is not applied" >&2
            exit 1
        fi
        """.trimIndent(),
    )
}
tasks.register("generateDocs") {
    group = "documentation"
    description = "Generate docs."
    dependsOn(generateCompareHtml, docsSite)
}
tasks.register("assembleWithDocs") {
    group = "build"
    description =
        "Runs all assemble tasks plus generateDocs (Zensical + Python). Plain `./gradlew assemble` stays JVM-only."
    dependsOn(tasks.assemble, tasks.named("generateDocs"))
}

tasks.register("syncReadmeVersions") {
    group = "documentation"
    description =
        "Rewrite README and docs/older-releases.md Maven/Gradle coordinates, release downloads and Spotless example versions from gradle.properties."
    val readmeFile = File(rootProject.rootDir, "README.md")
    val olderReleasesFile = File(rootProject.rootDir, "docs/older-releases.md")
    // Snapshot at configuration time so doLast does not capture Project (configuration cache).
    val readmeCoordsGroup =
        providers.gradleProperty("readmeMavenCoordinatesGroup").orElse("io.github.agustafson.princeofspace")
    val readmeCoordsVersion =
        providers.gradleProperty("readmeMavenCoordinatesVersion").orElse(version.toString())
    // No fallback to the release version: built-in Spotless steps hardcode the old Maven group, so it must not leak here.
    val readmeSpotlessBuiltInVersion = providers.gradleProperty("readmeSpotlessBuiltInVersion")
    onlyIf {
        val ci = System.getenv("CI") == "true"
        val allowInCi = System.getenv("RUN_README_SYNC") == "true"
        !ci || allowInCi
    }
    doLast {
        val group = readmeCoordsGroup.get()
        val v = readmeCoordsVersion.get()
        val builtInVersion = readmeSpotlessBuiltInVersion.get()
        fun rewrite(text: String): String {
            var result = text
            // Keep the transfer notice intact; only published coordinates and their display labels follow this property.
            val migratedGroups =
                listOf("io.github.agustafson.princeofspace", "io.github.space-format.prince-of-space")
            val groupPattern = "(?:${migratedGroups.joinToString("|") { Regex.escape(it) }})"
            val coordinate = Regex("($groupPattern)(:prince-of-space-[a-z-]+:)([^\\s`\"]+)")
            result = coordinate.replace(result) { mr -> "${group}${mr.groupValues[2]}$v" }
            val mavenXmlCoord =
                Regex(
                    "(<groupId>)$groupPattern(</groupId>\\s*<artifactId>prince-of-space-[a-z-]+</artifactId>\\s*<version>)([^<]+)(</version>)",
                    setOf(RegexOption.MULTILINE),
                )
            result = mavenXmlCoord.replace(result) { mr -> "${mr.groupValues[1]}$group${mr.groupValues[2]}$v${mr.groupValues[4]}" }
            val groupUrl =
                Regex(
                    "(https://(?:img\\.shields\\.io/maven-central/v|central\\.sonatype\\.com/(?:artifact|namespace))/)$groupPattern(?=/|\\)|[?#\\s])",
                )
            result = groupUrl.replace(result) { mr -> "${mr.groupValues[1]}$group" }
            val namespaceGroupLabel =
                Regex("(\\[`)$groupPattern(`\\]\\(https://central\\.sonatype\\.com/namespace/)")
            result = namespaceGroupLabel.replace(result) { mr -> "${mr.groupValues[1]}$group${mr.groupValues[2]}" }
            val artifactGroupLabel = Regex("(Group ID: \\*\\*`)$groupPattern(`\\*\\*\\.)")
            result = artifactGroupLabel.replace(result) { mr -> "${mr.groupValues[1]}$group${mr.groupValues[2]}" }
            // Native Spotless DSL examples don't carry a groupId/artifactId, so they need their own patterns.
            val princeOfSpaceGradleDsl = Regex("(princeOfSpace\\(\")([^\"]+)(\"\\))")
            result = princeOfSpaceGradleDsl.replace(result) { mr -> "${mr.groupValues[1]}$builtInVersion${mr.groupValues[3]}" }
            val princeOfSpaceMavenDsl =
                Regex(
                    "(<princeOfSpace>\\s*<version>)([^<]+)(</version>\\s*</princeOfSpace>)",
                    setOf(RegexOption.MULTILINE),
                )
            result = princeOfSpaceMavenDsl.replace(result) { mr -> "${mr.groupValues[1]}$builtInVersion${mr.groupValues[3]}" }
            // Released files are named after the version, as is the tag in their download address.
            val releaseTag = Regex("(/releases/download/v)\\d+\\.\\d+\\.\\d+(/)")
            result = releaseTag.replace(result) { mr -> "${mr.groupValues[1]}$v${mr.groupValues[2]}" }
            val releaseFile =
                Regex("((?:intellij-plugin|prince-of-space-cli|prince-of-space-vscode)-)\\d+\\.\\d+\\.\\d+(\\.(?:jar|zip|vsix))")
            result = releaseFile.replace(result) { mr -> "${mr.groupValues[1]}$v${mr.groupValues[2]}" }
            // Link label is [`gradle.properties`] — there is no bare "gradle.properties](" substring.
            val quickStart =
                Regex("(\\]\\(gradle\\.properties\\):\\*\\* )`[^`]+`")
            result = quickStart.replace(result) { mr -> "${mr.groupValues[1]}`$v`" }
            return result
        }
        for (file in listOf(readmeFile, olderReleasesFile)) {
            file.writeText(rewrite(file.readText(StandardCharsets.UTF_8)), StandardCharsets.UTF_8)
        }
    }
}

tasks.register("syncReadmePerfSection") {
    group = "documentation"
    description =
        "Replace the <!-- sync:perf:start --> … <!-- sync:perf:end --> block in README.md using docs/perf-results/spring-framework.md."
    val readmeFile = File(rootProject.rootDir, "README.md")
    val perfReportFile = File(rootProject.rootDir, "docs/perf-results/spring-framework.md")
    inputs.file(perfReportFile)
    outputs.file(readmeFile)
    onlyIf {
        val ci = System.getenv("CI") == "true"
        val allowInCi = System.getenv("RUN_README_SYNC") == "true"
        !ci || allowInCi
    }
    doLast {
        val reportFile = perfReportFile
        require(reportFile.exists()) {
            "Missing ${reportFile.path}; run :formatter-benchmark:run with PRINCE_BENCH_ROOT set first."
        }
        val readme = readmeFile.readText(StandardCharsets.UTF_8)
        val startMarker = "<!-- sync:perf:start -->"
        val endMarker = "<!-- sync:perf:end -->"
        val startIdx = readme.indexOf(startMarker)
        val endIdx = readme.indexOf(endMarker)
        require(startIdx >= 0 && endIdx > startIdx) {
            "README.md must contain '$startMarker' and '$endMarker' around the Spring benchmark section."
        }

        val report = reportFile.readText(StandardCharsets.UTF_8)
        val generated = SpringBenchmarkReadmeInsert.fromReport(report)

        val before = readme.substring(0, startIdx + startMarker.length)
        val after = readme.substring(endIdx)
        readmeFile.writeText("$before\n\n$generated\n\n$after", StandardCharsets.UTF_8)
    }
}

tasks.register("refreshSpringBenchmarkReadme") {
    group = "documentation"
    description =
        "Run :formatter-benchmark:run (needs PRINCE_BENCH_ROOT), then sync README perf block and coordinates."
}

tasks.register("verifyStagedPublications") {
    val stagingDirectory = project.layout.buildDirectory.dir(PublishedCoordinates.STAGING_REPOSITORY_DIRECTORY)
    val releaseVersion = project.version.toString()
    group = "verification"
    description = "Assert the normal staging directory contains the four new-group POMs for the project release version."
    mustRunAfter(
        ":core:publishAllPublicationsToStagingRepository",
        ":core-bundled:publishAllPublicationsToStagingRepository",
        ":spotless:publishAllPublicationsToStagingRepository",
        ":cli:publishAllPublicationsToStagingRepository",
    )
    doLast {
        val coordinates = StagedPublicationGuard.verifyNormal(stagingDirectory.get().asFile, releaseVersion)
        logger.lifecycle("Verified one normal publication for each artifact:")
        coordinates.forEach { logger.lifecycle(it) }
    }
}

val stageRelocationPoms = tasks.register("stageRelocationPoms") {
    val relocationVersion = project.providers.gradleProperty("relocationVersion")
    val relocationStagingDir = project.layout.buildDirectory.dir(PublishedCoordinates.RELOCATION_STAGING_DIRECTORY)
    val rootProjectDirectory = project.rootProject.projectDir
    group = "publishing"
    description = "Stage one POM-only old-group relocation for each artifact at the explicitly supplied relocationVersion."
    inputs.property("relocationVersion", relocationVersion.orElse("not-supplied"))
    outputs.dir(relocationStagingDir)
    doLast {
        val version = relocationVersion.orNull ?: throw GradleException("Pass -PrelocationVersion=<released-version> to stage relocation POMs.")
        val poms = RelocationPomStager.stage(relocationStagingDir.get().asFile, version)
        logger.lifecycle("Staged ${poms.size} relocation POMs for $version:")
        poms.forEach { logger.lifecycle(it.relativeTo(rootProjectDirectory).path) }
    }
}

tasks.register("verifyRelocationPoms") {
    val relocationVersion = project.providers.gradleProperty("relocationVersion")
    val relocationStagingDir = project.layout.buildDirectory.dir(PublishedCoordinates.RELOCATION_STAGING_DIRECTORY)
    group = "verification"
    description = "Assert the staged relocation set contains only old-group POMs redirecting to the same new-group release."
    // Signing sidecars can be added between staging and validation without regenerating the POM set.
    mustRunAfter(stageRelocationPoms)
    doLast {
        val version = relocationVersion.orNull ?: throw GradleException("Pass -PrelocationVersion=<released-version> to verify relocation POMs.")
        val coordinates = StagedPublicationGuard.verifyRelocation(relocationStagingDir.get().asFile, version)
        logger.lifecycle("Verified one POM-only relocation for each artifact:")
        coordinates.forEach { logger.lifecycle(it) }
    }
}

tasks.named("assemble") {
    dependsOn(tasks.named("syncReadmeVersions"))
}

afterEvaluate {
    tasks.named("syncReadmePerfSection").configure {
        mustRunAfter(project(":formatter-benchmark").tasks.named("run"))
    }
    tasks.named("syncReadmeVersions").configure {
        mustRunAfter(tasks.named("syncReadmePerfSection"))
    }
    tasks.named("refreshSpringBenchmarkReadme").configure {
        dependsOn(
            project(":formatter-benchmark").tasks.named("run"),
            tasks.named("syncReadmePerfSection"),
            tasks.named("syncReadmeVersions"),
        )
    }
    tasks.named("spotlessMarkdown").configure {
        mustRunAfter(tasks.named("syncReadmePerfSection"))
        mustRunAfter(tasks.named("syncReadmeVersions"))
    }
}
