package io.princeofspace.gradle

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files

object RelocationPomStager {
    private val releaseVersionPattern = Regex("[0-9]+\\.[0-9]+\\.[0-9]+")

    fun stage(stagingDir: File, version: String): List<File> {
        require(releaseVersionPattern.matches(version)) { "Relocation version must be a stable numeric release: $version" }
        // Remove an earlier local run so a stale version cannot join the four-POM release set.
        // Files.walk does not follow links, unlike File.deleteRecursively, so nothing outside is deleted.
        if (stagingDir.exists()) {
            Files.walk(stagingDir.toPath()).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
        }

        val stagedPoms =
            PublishedCoordinates.ARTIFACT_DESCRIPTIONS.map { (artifactId, description) ->
                val pom =
                    stagingDir.resolve(PublishedCoordinates.LEGACY_GROUP.replace('.', File.separatorChar))
                        .resolve(artifactId)
                        .resolve(version)
                        .resolve("$artifactId-$version.pom")
                pom.parentFile.mkdirs()
                pom.writeText(pomText(artifactId, description, version), StandardCharsets.UTF_8)
                pom
            }.sortedBy(File::getPath)

        return stagedPoms
    }

    private fun pomText(artifactId: String, description: String, version: String): String =
        """<?xml version="1.0" encoding="UTF-8"?>
           |<project xmlns="http://maven.apache.org/POM/4.0.0">
           |  <modelVersion>4.0.0</modelVersion>
           |  <groupId>${PublishedCoordinates.LEGACY_GROUP}</groupId>
           |  <artifactId>$artifactId</artifactId>
           |  <version>$version</version>
           |  <packaging>pom</packaging>
           |  <name>$artifactId</name>
           |  <description>$description</description>
           |  <url>https://github.com/space-format/prince-of-space</url>
           |  <licenses>
           |    <license>
           |      <name>The Apache License, Version 2.0</name>
           |      <url>http://www.apache.org/licenses/LICENSE-2.0.txt</url>
           |    </license>
           |  </licenses>
           |  <developers>
           |    <developer>
           |      <id>prince-of-space</id>
           |      <name>prince-of-space contributors</name>
           |    </developer>
           |  </developers>
           |  <scm>
           |    <connection>scm:git:https://github.com/space-format/prince-of-space.git</connection>
           |    <developerConnection>scm:git:ssh://git@github.com/space-format/prince-of-space.git</developerConnection>
           |    <url>https://github.com/space-format/prince-of-space</url>
           |  </scm>
           |  <distributionManagement>
           |    <relocation>
           |      <groupId>${PublishedCoordinates.GROUP}</groupId>
           |      <artifactId>$artifactId</artifactId>
           |      <version>$version</version>
           |    </relocation>
           |  </distributionManagement>
           |</project>
           |""".trimMargin()
}
