package io.princeofspace.gradle

import java.io.File
import java.io.IOException
import javax.xml.parsers.DocumentBuilderFactory
import org.gradle.api.GradleException
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.w3c.dom.NodeList
import org.xml.sax.ErrorHandler
import org.xml.sax.SAXException
import org.xml.sax.SAXParseException

/**
 * Guards a release staging directory: exactly one POM per published artifact, all under one group
 * and one version.
 *
 * The expected group and artifact ids come from [PublishedCoordinates], which holds them as literals
 * so this guard cannot become tautological and blind to the wrong group it exists to catch.
 */
object StagedPublicationGuard {
    private const val FAILURE_PREFIX = "Staged publication verification failed: "

    /**
     * Every check against a staging directory: existence, POM count, then group, artifact and version.
     * @throws GradleException carrying [FAILURE_PREFIX] and the reason, which release logs are searched for.
     */
    @JvmStatic
    fun verifyStaged(stagingDir: File): List<String> =
        try {
            verify(pomsIn(stagingDir).map { it.readText(Charsets.UTF_8) })
        } catch (error: IOException) {
            throw failure(error)
        } catch (error: SAXException) {
            throw failure(error)
        } catch (error: IllegalStateException) {
            throw failure(error)
        }

    /** Staged POMs in path order, so when more than one POM is wrong the guard reports the same one every run. */
    @JvmStatic
    fun pomsIn(stagingDir: File): List<File> {
        if (!stagingDir.isDirectory) {
            error("Staging directory does not exist: ${stagingDir.path}")
        }
        return stagingDir.walkTopDown().filter { it.isFile && it.name.endsWith(".pom") }.sortedBy { it.path }.toList()
    }

    /** The count, group, artifact and version checks; returns sorted `group:artifact:version` lines. */
    @JvmStatic
    fun verify(pomTexts: List<String>): List<String> {
        // Count against the artifact set: a duplicate plus a missing POM passes here and is caught by
        // the artifact-set check below, so each failure names what is actually wrong.
        if (pomTexts.size != PublishedCoordinates.ARTIFACT_IDS.size) {
            error("Expected ${PublishedCoordinates.ARTIFACT_IDS.size} POMs, found ${pomTexts.size}")
        }
        val coordinates = pomTexts.map { coordinatesOf(it) }
        val groups = coordinates.map { it.group }.toSet()
        val artifacts = coordinates.map { it.artifact }.toSet()
        val versions = coordinates.map { it.version }.toSet()
        if (groups != setOf(PublishedCoordinates.GROUP)) {
            error("Expected only ${PublishedCoordinates.GROUP}, found ${pythonStyleList(groups.sorted())}")
        }
        if (artifacts != PublishedCoordinates.ARTIFACT_IDS) {
            error(
                "Expected artifacts ${pythonStyleList(PublishedCoordinates.ARTIFACT_IDS.sorted())}, " +
                    "found ${pythonStyleList(artifacts.sorted())}",
            )
        }
        if (versions.size != 1) {
            error("Expected one shared version, found ${pythonStyleList(versions.sorted())}")
        }
        return coordinates.map { "${it.group}:${it.artifact}:${it.version}" }.sorted()
    }

    /**
     * First direct child of [root] named [name] in the root's namespace, and the text before that
     * child's first sub-element.
     *
     * Direct children only: generated POMs nest `groupId`, `artifactId` and `version` inside
     * `dependencies`, where a third-party group would otherwise be read as the published one.
     * An element with no text node reads as missing, so an emptied `<groupId></groupId>` fails here
     * instead of passing as an empty group; `textContent` would return "" and hide it.
     */
    @JvmStatic
    fun directText(root: Element, name: String): String {
        val namespace = root.namespaceURI ?: ""
        val child =
            root.childNodes.elements().firstOrNull { it.localName == name && (it.namespaceURI ?: "") == namespace }
                ?: error("POM is missing its top-level $name")
        val text = StringBuilder()
        var sawText = false
        var node = child.firstChild
        while (node != null && (node.nodeType == Node.TEXT_NODE || node.nodeType == Node.CDATA_SECTION_NODE)) {
            text.append(node.nodeValue)
            sawText = true
            node = node.nextSibling
        }
        if (!sawText) {
            error("POM is missing its top-level $name")
        }
        return text.toString().trim()
    }

    private data class Coordinate(val group: String, val artifact: String, val version: String)

    private fun coordinatesOf(pomText: String): Coordinate {
        val root = parse(pomText).documentElement
        return Coordinate(directText(root, "groupId"), directText(root, "artifactId"), directText(root, "version"))
    }

    private fun parse(pomText: String): Document {
        val factory =
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                // Staged POMs are this build's own output, but the guard runs in the release workflow:
                // a doctype or external entity in a POM must not reach the network or the disk.
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
                setFeature("http://xml.org/sax/features/external-general-entities", false)
                setFeature("http://xml.org/sax/features/external-parameter-entities", false)
                isXIncludeAware = false
                isExpandEntityReferences = false
            }
        return factory.newDocumentBuilder()
            .apply {
                // The default handler prints "[Fatal Error]" to stderr before the parse exception
                // reaches the task, which would report the same malformed POM twice.
                setErrorHandler(
                    object : ErrorHandler {
                        override fun warning(exception: SAXParseException) = throw exception

                        override fun error(exception: SAXParseException) = throw exception

                        override fun fatalError(exception: SAXParseException) = throw exception
                    },
                )
            }
            .parse(pomText.byteInputStream(Charsets.UTF_8))
    }

    private fun NodeList.elements(): Sequence<Element> = sequence {
        for (index in 0 until length) {
            val node = item(index)
            if (node.nodeType == Node.ELEMENT_NODE) {
                yield(node as Element)
            }
        }
    }

    private fun failure(cause: Throwable): GradleException =
        GradleException("$FAILURE_PREFIX${cause.message ?: cause.toString()}")
}
