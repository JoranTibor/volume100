// SPDX-License-Identifier: GPL-3.0-or-later
// Pure Kotlin: the percent -> (hardware step, dB gain) math. No Android code, so it is
// unit-tested on any computer with `./gradlew :core:test`.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(17) }

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }
