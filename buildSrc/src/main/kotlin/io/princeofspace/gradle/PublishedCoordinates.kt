package io.princeofspace.gradle

/**
 * The coordinates this project publishes under.
 *
 * These are literals on purpose. Deriving them from `project.group` or from the four `publishing`
 * blocks would make the release guards tautological and blind to the wrong group they exist to
 * catch (see TDR-036 in `docs/technical-decision-register.md`).
 */
object PublishedCoordinates {
    /** Group every artifact publishes under after the organization move. */
    const val GROUP = "io.github.space-format.prince-of-space"

    /** Group of the last release published before the move; README coordinates still point at it. */
    const val LEGACY_GROUP = "io.github.agustafson.princeofspace"

    /** The four artifacts a release stages, one POM each. */
    val ARTIFACT_IDS: Set<String> =
        setOf(
            "prince-of-space-core",
            "prince-of-space-bundled",
            "prince-of-space-spotless",
            "prince-of-space-cli",
        )
}
