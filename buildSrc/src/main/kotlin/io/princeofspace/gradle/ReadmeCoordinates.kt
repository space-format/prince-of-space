package io.princeofspace.gradle

import org.gradle.api.provider.Provider
import org.gradle.api.provider.ProviderFactory

/**
 * The two `gradle.properties` keys that drive README coordinates, named in one place so the
 * release sync and its CI guard cannot drift apart when a property is renamed.
 */
object ReadmeCoordinates {
    const val GROUP_PROPERTY = "readmeMavenCoordinatesGroup"
    const val VERSION_PROPERTY = "readmeMavenCoordinatesVersion"

    @JvmStatic
    fun group(providers: ProviderFactory): Provider<String> =
        providers.gradleProperty(GROUP_PROPERTY).orElse(PublishedCoordinates.LEGACY_GROUP)

    /** No fallback: a caller that needs the published version must fail when the property is absent. */
    @JvmStatic
    fun version(providers: ProviderFactory): Provider<String> = providers.gradleProperty(VERSION_PROPERTY)
}
