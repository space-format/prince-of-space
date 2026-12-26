package io.princeofspace.gradle

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class StagedPublicationGuardTest {
    @Rule
    @JvmField
    val temporaryFolder = TemporaryFolder(File("build/tmp"))
    private val newGroup = "io.github.space-format.prince-of-space"
    private val oldGroup = "io.github.agustafson.princeofspace"
    private val artifactIds =
        setOf(
            "prince-of-space-core",
            "prince-of-space-bundled",
            "prince-of-space-spotless",
            "prince-of-space-cli",
        )

    @Test
    fun acceptsPublicationsUnderTheNewGroup() {
        val staging = temporaryDirectory()
        writePoms(staging, newGroup, "2.4.2")

        val coordinates = StagedPublicationGuard.verify(staging.toFile(), "2.4.2")

        assertEquals(
            artifactIds.map { "$newGroup:$it:2.4.2" }.sorted(),
            coordinates,
        )
    }

    @Test
    fun rejectsOldGroupPoms() {
        val staging = temporaryDirectory()
        writePoms(staging, oldGroup, "2.4.2")

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verify(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("Expected only $newGroup"))
    }

    @Test
    fun rejectsRelocationMetadata() {
        val staging = temporaryDirectory()
        writePoms(staging, newGroup, "2.4.2", relocation = true)

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verify(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("must not contain relocation metadata"))
    }

    @Test
    fun rejectsMultipleDistributionManagementElementsWithoutRelocation() {
        val staging = temporaryDirectory()
        writePoms(staging, newGroup, "2.4.2", extraManagement = "<distributionManagement/><distributionManagement/>")

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verify(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("multiple top-level distributionManagement elements"))
    }

    private fun temporaryDirectory(): Path = temporaryFolder.newFolder().toPath()

    private fun writePoms(
        staging: Path,
        group: String,
        version: String,
        relocation: Boolean = false,
        extraManagement: String = "",
    ) {
        for (artifactId in artifactIds) {
            val artifactDirectory = staging.resolve(group.replace('.', '/')).resolve(artifactId).resolve(version)
            Files.createDirectories(artifactDirectory)
            Files.writeString(
                artifactDirectory.resolve("$artifactId-$version.pom"),
                """<?xml version="1.0" encoding="UTF-8"?>
                   |<project xmlns="http://maven.apache.org/POM/4.0.0">
                   |  <modelVersion>4.0.0</modelVersion>
                   |  <groupId>$group</groupId>
                   |  <artifactId>$artifactId</artifactId>
                   |  <version>$version</version>
                   |  <packaging>jar</packaging>
                   |${extraManagement}
                   |${if (relocation) "  <distributionManagement><relocation><groupId>x</groupId><artifactId>y</artifactId><version>$version</version></relocation></distributionManagement>" else ""}
                   |</project>
                   |""".trimMargin(),
            )
        }
    }
}
