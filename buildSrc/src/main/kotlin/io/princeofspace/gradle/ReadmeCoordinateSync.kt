package io.princeofspace.gradle

/**
 * Rewrites the published Maven coordinates in README markdown.
 *
 * `syncReadmeVersions` and `verifyReadmeCoordinateSync` both call this, so the CI guard asserts the
 * code the release sync runs instead of a copy of it. Each pattern matches a coordinate, a badge or
 * namespace URL, or a display label; none matches the project-move notice, whose prose names both
 * the legacy and the target group on purpose.
 */
object ReadmeCoordinateSync {
    private val MIGRATED_GROUPS = listOf(PublishedCoordinates.LEGACY_GROUP, PublishedCoordinates.GROUP)

    @JvmStatic
    fun apply(text: String, group: String, version: String): String {
        var result = text
        val groupPattern = "(?:${MIGRATED_GROUPS.joinToString("|") { Regex.escape(it) }})"
        val coordinate = Regex("($groupPattern)(:prince-of-space-[a-z-]+:)([^\\s`\"]+)")
        result = coordinate.replace(result) { mr -> "${group}${mr.groupValues[2]}$version" }
        val mavenXmlCoord =
            Regex(
                "(<groupId>)$groupPattern(</groupId>\\s*<artifactId>prince-of-space-[a-z-]+</artifactId>\\s*<version>)([^<]+)(</version>)",
                setOf(RegexOption.MULTILINE),
            )
        result =
            mavenXmlCoord.replace(result) { mr ->
                "${mr.groupValues[1]}$group${mr.groupValues[2]}$version${mr.groupValues[4]}"
            }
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
        result = princeOfSpaceGradleDsl.replace(result) { mr -> "${mr.groupValues[1]}$version${mr.groupValues[3]}" }
        val princeOfSpaceMavenDsl =
            Regex(
                "(<princeOfSpace>\\s*<version>)([^<]+)(</version>\\s*</princeOfSpace>)",
                setOf(RegexOption.MULTILINE),
            )
        result = princeOfSpaceMavenDsl.replace(result) { mr -> "${mr.groupValues[1]}$version${mr.groupValues[3]}" }
        // Link label is [`gradle.properties`] - there is no bare "gradle.properties](" substring.
        val quickStart =
            Regex("(\\]\\(gradle\\.properties\\):\\*\\* )`[^`]+`")
        result = quickStart.replace(result) { mr -> "${mr.groupValues[1]}`$version`" }
        return result
    }
}
