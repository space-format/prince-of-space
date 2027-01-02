package io.princeofspace.gradle

object PublishedCoordinates {
    const val STAGING_REPOSITORY_DIRECTORY = "staging-deploy"
    const val RELOCATION_STAGING_DIRECTORY = "relocation-staging"
    const val GROUP = "io.github.space-format.prince-of-space"
    const val LEGACY_GROUP = "io.github.agustafson.princeofspace"

    val ARTIFACT_DESCRIPTIONS: Map<String, String> =
        linkedMapOf(
            "prince-of-space-core" to "Deterministic Java source formatter (core library)",
            "prince-of-space-bundled" to "Shaded prince-of-space with no transitive dependencies",
            "prince-of-space-spotless" to "Spotless FormatterStep integration for prince-of-space",
            "prince-of-space-cli" to
                ("Self-contained CLI for prince-of-space; runnable via `java -jar` and " +
                    "intended for invocation from external tools (e.g. Maven's Spotless nativeCmd step)"),
        )

    val ARTIFACT_IDS: Set<String> = ARTIFACT_DESCRIPTIONS.keys
}
