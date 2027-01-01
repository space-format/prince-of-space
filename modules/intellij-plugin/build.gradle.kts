buildscript {
    dependencies {
        constraints {
            // Raise the versions the IntelliJ Platform Gradle Plugin brings in.
            // Remove each once that plugin resolves the same version or newer by itself.
            classpath(libs.jackson.core)
            classpath(libs.jackson.databind)
            classpath(libs.jsoup)
        }
    }
}

plugins {
    java
    alias(libs.plugins.intellij.platform)
}

base {
    archivesName.set("prince-of-space-intellij-plugin")
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        intellijIdeaCommunity("2023.3.6")
        bundledPlugin("com.intellij.java")
    }
    implementation(project(":core"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
}

tasks.test {
    useJUnitPlatform()
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "233"
            // Omit upper bound so the plugin installs on current and future IDEs.
            // provider { null } tells the Gradle plugin not to emit an until-build attribute,
            // which is the Marketplace-compliant way to leave the upper bound open.
            untilBuild = provider { null }
        }
    }
}
