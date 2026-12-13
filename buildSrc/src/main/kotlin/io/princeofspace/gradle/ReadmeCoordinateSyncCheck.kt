package io.princeofspace.gradle

/**
 * Asserts [ReadmeCoordinateSync] rewrites every published coordinate on the committed fixture and
 * leaves the move notice alone.
 *
 * Everything happens in memory: the guard never writes `README.md`, so a killed CI step cannot leave
 * the working tree dirty.
 */
object ReadmeCoordinateSyncCheck {
    private const val NOTICE_PREFIX = "> **Project move:**"

    @JvmStatic
    fun verify(fixtureText: String, version: String) {
        val notice =
            fixtureText.lineSequence().firstOrNull { it.startsWith(NOTICE_PREFIX) }
                ?: error("README sync fixture is missing its $NOTICE_PREFIX line")
        val actual = ReadmeCoordinateSync.apply(fixtureText, PublishedCoordinates.GROUP, version)

        val group = PublishedCoordinates.GROUP
        val required =
            listOf(
                notice,
                "https://img.shields.io/maven-central/v/$group/prince-of-space-core.svg",
                "https://central.sonatype.com/artifact/$group/prince-of-space-core",
                "[`$group`](https://central.sonatype.com/namespace/$group)",
                "implementation(\"$group:prince-of-space-core:$version\")",
                "<groupId>$group</groupId>",
                "Group ID: **`$group`**.",
            )
        val missing = required.filter { it !in actual }
        if (missing.isNotEmpty()) {
            error("README sync omitted expected text: ${pythonStyleList(missing)}")
        }

        // Before the old-group scan: a rewritten notice would otherwise hide itself in the exclusion below.
        val prose =
            actual.lineSequence().firstOrNull { it.startsWith(NOTICE_PREFIX) }
                ?: error("README sync dropped the $NOTICE_PREFIX line")
        if (prose != notice) {
            error("README sync changed the move notice:\n$prose")
        }

        // The notice legitimately names both groups, so only the other lines may not carry the legacy one.
        val outsideNotice = actual.lines().filter { it != notice }.joinToString("\n")
        if (outsideNotice.contains(PublishedCoordinates.LEGACY_GROUP)) {
            error("README sync left the old group in a coordinate, label, badge, or URL")
        }
    }
}
