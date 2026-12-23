package io.princeofspace.gradle

import java.io.File
import java.io.IOException
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import org.xml.sax.SAXException

object StagedPublicationGuard {
    private val releaseVersionPattern = Regex("[0-9]+\\.[0-9]+\\.[0-9]+")
    private val relocationSidecarPattern = Regex(".+\\.pom(?:\\.asc|\\.(?:md5|sha1|sha256|sha512))?")

    fun verifyNormal(stagingDir: File, expectedVersion: String): List<String> {
        requireStableVersion(expectedVersion)
        val poms = readPoms(stagingDir)
        val coordinates = verifyCoordinates(poms, PublishedCoordinates.GROUP, expectedVersion)
        if (coordinates.any { relocationOf(it.pom) != null }) {
            fail("Normal release POMs must not contain relocation metadata")
        }
        return coordinates.map { it.coordinate.toString() }.sorted()
    }

    fun verifyRelocation(stagingDir: File, expectedVersion: String): List<String> {
        requireStableVersion(expectedVersion)
        val files = filesIn(stagingDir)
        val unexpected = files.filterNot { relocationSidecarPattern.matches(it.name) }
        if (unexpected.isNotEmpty()) {
            fail("Relocation staging may contain only POMs and POM sidecars, found ${formatFiles(unexpected)}")
        }

        val coordinates = verifyCoordinates(readPoms(stagingDir), PublishedCoordinates.LEGACY_GROUP, expectedVersion)
        for (staged in coordinates) {
            if (packagingOf(staged.pom) != "pom") {
                fail("${staged.coordinate} is not a POM-only publication")
            }
            val relocation = relocationOf(staged.pom)
                ?: fail("${staged.coordinate} is missing distributionManagement/relocation")
            val expected = Coordinate(PublishedCoordinates.GROUP, staged.coordinate.artifact, expectedVersion)
            if (relocation != expected) {
                fail("${staged.coordinate} relocates to $relocation instead of $expected")
            }
        }
        return coordinates.map { "${it.coordinate} -> ${PublishedCoordinates.GROUP}:${it.coordinate.artifact}:$expectedVersion" }.sorted()
    }

    private data class Coordinate(val group: String, val artifact: String, val version: String) {
        override fun toString(): String = "$group:$artifact:$version"
    }

    private data class StagedPom(val pom: Document, val coordinate: Coordinate)

    private fun readPoms(stagingDir: File): List<StagedPom> {
        val poms = filesIn(stagingDir).filter { it.name.endsWith(".pom") }.sortedBy(File::getPath)
        return poms.map { file ->
            val document = parse(file)
            val root = document.documentElement
            StagedPom(
                document,
                Coordinate(
                    directText(root, "groupId"),
                    directText(root, "artifactId"),
                    directText(root, "version"),
                ),
            )
        }
    }

    private fun verifyCoordinates(poms: List<StagedPom>, expectedGroup: String, expectedVersion: String): List<StagedPom> {
        if (poms.size != PublishedCoordinates.ARTIFACT_IDS.size) {
            fail("Expected ${PublishedCoordinates.ARTIFACT_IDS.size} POMs, found ${poms.size}")
        }
        val groups = poms.map { it.coordinate.group }.toSet()
        if (groups != setOf(expectedGroup)) {
            fail("Expected only $expectedGroup, found ${groups.sorted()}")
        }
        val artifacts = poms.map { it.coordinate.artifact }.toSet()
        if (artifacts != PublishedCoordinates.ARTIFACT_IDS) {
            fail("Expected artifacts ${PublishedCoordinates.ARTIFACT_IDS.sorted()}, found ${artifacts.sorted()}")
        }
        val versions = poms.map { it.coordinate.version }.toSet()
        if (versions != setOf(expectedVersion)) {
            fail("Expected version $expectedVersion, found ${versions.sorted()}")
        }
        return poms
    }

    private fun filesIn(stagingDir: File): List<File> {
        if (!stagingDir.isDirectory) {
            fail("Staging directory does not exist: ${stagingDir.path}")
        }
        return stagingDir.walkTopDown().filter(File::isFile).sortedBy(File::getPath).toList()
    }

    private fun parse(file: File): Document =
        try {
            // A staged POM is data, not permission to resolve external files or network entities.
            val factory =
                DocumentBuilderFactory.newInstance().apply {
                    isNamespaceAware = true
                    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                    setFeature("http://xml.org/sax/features/external-general-entities", false)
                    setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                    isXIncludeAware = false
                    isExpandEntityReferences = false
                }
            factory.newDocumentBuilder().parse(file)
        } catch (error: IOException) {
            fail("Could not read ${file.path}: ${error.message}")
        } catch (error: SAXException) {
            fail("Could not parse ${file.path}: ${error.message}")
        } catch (error: Exception) {
            fail("Could not configure the POM parser: ${error.message}")
        }

    private fun directText(root: Element, name: String): String {
        val child = childElements(root, name).singleOrNull() ?: fail("POM is missing its top-level $name")
        val value = child.textContent.trim()
        if (value.isEmpty()) {
            fail("POM is missing its top-level $name")
        }
        return value
    }

    private fun packagingOf(document: Document): String? =
        childElements(document.documentElement, "packaging").singleOrNull()?.textContent?.trim()

    private fun relocationOf(document: Document): Coordinate? {
        val managementElements = childElements(document.documentElement, "distributionManagement")
        if (managementElements.isEmpty()) return null
        if (managementElements.size != 1) fail("POM has multiple top-level distributionManagement elements")
        val relocations = childElements(managementElements.single(), "relocation")
        if (relocations.isEmpty()) return null
        if (relocations.size != 1) fail("POM has multiple distributionManagement/relocation elements")
        val relocation = relocations.single()
        return Coordinate(
            directText(relocation, "groupId"),
            directText(relocation, "artifactId"),
            directText(relocation, "version"),
        )
    }

    private fun childElements(parent: Element, name: String): List<Element> {
        val namespace = parent.namespaceURI ?: ""
        return parent.childNodes.elements().filter { element ->
            val localName = element.localName ?: element.tagName.substringAfter(':')
            localName == name && (element.namespaceURI ?: "") == namespace
        }
    }

    private fun NodeList.elements(): List<Element> =
        (0 until length).mapNotNull { index ->
            val node = item(index)
            if (node.nodeType == Node.ELEMENT_NODE) node as Element else null
        }

    private fun requireStableVersion(version: String) {
        if (!releaseVersionPattern.matches(version)) {
            fail("Expected a stable numeric release version, found $version")
        }
    }

    private fun formatFiles(files: List<File>): List<String> = files.map(File::getPath).sorted()

    private fun fail(message: String): Nothing =
        throw IllegalStateException("Staged publication verification failed: $message")
}
