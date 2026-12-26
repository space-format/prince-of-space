package io.princeofspace.gradle

object PublishedCoordinates {
    const val STAGING_REPOSITORY_DIRECTORY = "staging-deploy"
    const val GROUP = "io.github.space-format.prince-of-space"

    val ARTIFACT_IDS: Set<String> =
        setOf(
            "prince-of-space-core",
            "prince-of-space-bundled",
            "prince-of-space-spotless",
            "prince-of-space-cli",
        )
}
