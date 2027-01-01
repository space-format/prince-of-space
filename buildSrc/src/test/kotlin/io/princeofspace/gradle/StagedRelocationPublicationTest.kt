package io.princeofspace.gradle

import java.io.File
import java.nio.file.FileSystemException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.Assume.assumeNoException
import org.junit.Rule
import org.junit.rules.TemporaryFolder

class StagedRelocationPublicationTest {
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
    fun acceptsNormalPublicationsUnderTheNewGroup() {
        val staging = temporaryDirectory()
        writePoms(staging, newGroup, "2.4.2")

        val coordinates = StagedPublicationGuard.verifyNormal(staging.toFile(), "2.4.2")

        assertEquals(
            artifactIds.map { "$newGroup:$it:2.4.2" }.sorted(),
            coordinates,
        )
    }

    @Test
    fun acceptsOnlyPOMsThatRedirectTheOldGroupToTheNewRelease() {
        val staging = temporaryDirectory()
        RelocationPomStager.stage(staging.toFile(), "2.4.3")

        val coordinates = StagedPublicationGuard.verifyRelocation(staging.toFile(), "2.4.3")

        assertEquals(
            artifactIds.map { "$oldGroup:$it:2.4.3 -> $newGroup:$it:2.4.3" }.sorted(),
            coordinates,
        )
        assertEquals(
            artifactIds.map { "${oldGroup.replace('.', '/')}/$it/2.4.3/$it-2.4.3.pom" }.toSet(),
            Files.walk(staging).use { paths ->
                paths
                    .filter { Files.isRegularFile(it) }
                    .map { staging.relativize(it).joinToString("/") }
                    .toList()
                    .toSet()
            },
        )
    }

    @Test
    fun stagingRemovesALinkWithoutDeletingWhatItPointsTo() {
        val staging = temporaryDirectory()
        val outside = temporaryDirectory()
        val keep = Files.writeString(outside.resolve("keep.txt"), "keep")
        val link = staging.resolve("link")
        try {
            Files.createSymbolicLink(link, outside.toAbsolutePath())
        } catch (failure: FileSystemException) {
            // Windows needs elevation or Developer Mode to create one.
            assumeNoException(failure)
        }

        RelocationPomStager.stage(staging.toFile(), "2.4.3")

        assertTrue(Files.exists(keep))
        assertTrue(Files.notExists(link, LinkOption.NOFOLLOW_LINKS))
    }

    @Test
    fun normalReleaseValidationRejectsRelocationMetadata() {
        val staging = temporaryDirectory()
        writePoms(
            staging,
            newGroup,
            "2.4.2",
            extraManagement = "<distributionManagement><relocation><groupId>x</groupId><artifactId>y</artifactId><version>2.4.2</version></relocation></distributionManagement>",
        )

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verifyNormal(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("must not contain relocation metadata"))
    }

    @Test
    fun normalReleaseValidationStillRejectsRelocationPoms() {
        val staging = temporaryDirectory()
        RelocationPomStager.stage(staging.toFile(), "2.4.2")

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verifyNormal(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("Expected only $newGroup"))
    }

    @Test
    fun relocationValidationAcceptsTheSignedAndChecksummedSetAndNothingElse() {
        val staging = temporaryDirectory()
        RelocationPomStager.stage(staging.toFile(), "2.4.3")
        val poms = Files.walk(staging).use { paths -> paths.filter { it.fileName.toString().endsWith(".pom") }.toList() }
        for (pom in poms) {
            for (suffix in listOf(".asc", ".md5", ".sha1", ".asc.md5", ".asc.sha1")) {
                Files.writeString(pom.resolveSibling("${pom.fileName}$suffix"), "sidecar")
            }
        }

        StagedPublicationGuard.verifyRelocation(staging.toFile(), "2.4.3")

        Files.writeString(poms.first().resolveSibling("stray.jar"), "stray")
        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verifyRelocation(staging.toFile(), "2.4.3")
            }
        assertTrue(failure.message.orEmpty().contains("only POMs and POM sidecars"))
    }

    @Test
    fun relocationValidationRejectsAPomPointingAtAnotherVersion() {
        val staging = temporaryDirectory()
        RelocationPomStager.stage(staging.toFile(), "2.4.2")
        val pom = Files.walk(staging).use { paths -> paths.filter { it.fileName.toString().endsWith(".pom") }.findFirst().orElseThrow() }
        val text = Files.readString(pom)
        val changed = Regex("<version>2\\.4\\.2</version>(?=\\s*</relocation>)").replaceFirst(text, "<version>2.4.3</version>")
        assertTrue(changed != text)
        Files.writeString(pom, changed)

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verifyRelocation(staging.toFile(), "2.4.2")
            }
        val artifactId = pom.fileName.toString().removeSuffix("-2.4.2.pom")
        assertTrue(
            failure.message.orEmpty().contains(
                "$oldGroup:$artifactId:2.4.2 relocates to $newGroup:$artifactId:2.4.3 instead of $newGroup:$artifactId:2.4.2",
            ),
        )
    }

    @Test
    fun rejectsMultipleDistributionManagementElementsWithoutRelocation() {
        val staging = temporaryDirectory()
        writePoms(staging, newGroup, "2.4.2", extraManagement = "<distributionManagement/><distributionManagement/>")

        val failure =
            assertFailsWith<IllegalStateException> {
                StagedPublicationGuard.verifyNormal(staging.toFile(), "2.4.2")
            }
        assertTrue(failure.message.orEmpty().contains("multiple top-level distributionManagement elements"))
    }

    private fun temporaryDirectory(): Path = temporaryFolder.newFolder().toPath()

    private fun writePoms(staging: Path, group: String, version: String, extraManagement: String = "") {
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
                   |$extraManagement
                   |</project>
                   |""".trimMargin(),
            )
        }
    }
}
