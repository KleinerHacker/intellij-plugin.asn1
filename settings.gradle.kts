/*
 * Copyright (c) KleinerHacker alias Pfeiffer C Soft 2026.
 * This work is licensed under the Apache License, Version 2.0.
 * You may not use this file except in compliance with the License.
 * You may obtain a copy of the License at:
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, this software is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and limitations.
 */

import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform

rootProject.name = "asn-1"

include(":resources")
include(":language")
include(":plugin")

pluginManagement {
    repositories {
        gradlePluginPortal()
    }
}

// Jackson alignment on the SETTINGS plugin classpath — the top-most (parent-first) classloader of the whole
// build. This classloader is the parent of every module's plugin classloader, so the jackson-core /
// jackson-databind found here win over whatever the module plugins (CycloneDX, Dokka, ...) resolve for
// themselves. If the versions differ, the parent's older jackson-core is combined with a newer
// jackson-dataformat-xml from the child ⇒ `NoSuchFieldError ... CLEAR_CURRENT_TOKEN_ON_CLOSE` in
// :plugin:cyclonedxBom (seen after Dokka 2.3.0 raised the module classpath to jackson 2.22.x while this pin
// was still 2.18.6). Pin the whole jackson family to the version the module plugins resolve to, so that
// core, databind and dataformat-xml are always one consistent release. Keep this in step with the jackson
// version that the plugins in plugin/build.gradle.kts pull in (see the :plugin:cyclonedxBom log).
// Exception: jackson-annotations is published WITHOUT patch releases (only `2.22`, never `2.22.3`).
buildscript {
    configurations.classpath {
        resolutionStrategy.eachDependency {
            if (requested.group.startsWith("com.fasterxml.jackson")) {
                useVersion(if (requested.name == "jackson-annotations") "2.22" else "2.22.3")
            }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("org.jetbrains.intellij.platform.settings") version "2.20.1"
}

// Relocate the local build cache when GRADLE_BUILD_CACHE_DIR is set. On CI the `build` job populates that
// directory and the two test jobs restore it, so the test jobs reuse the compilation output of the build
// instead of recompiling everything themselves (see .github/actions/setup-gradle). A directory inside the
// workspace is used there because it must be handed to actions/cache, which cannot reach into the Gradle
// user home managed by actions/setup-java. Without the variable Gradle keeps its default location.
buildCache {
    local {
        System.getenv("GRADLE_BUILD_CACHE_DIR")?.takeIf { it.isNotBlank() }?.let { directory = file(it) }
        // Every job pushes: the build job fills the cache, the test jobs add whatever they compile on top.
        isPush = true
    }
}

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.PREFER_SETTINGS)
    repositories {
        mavenCentral()
        gradlePluginPortal()

        // IntelliJ Platform Gradle Plugin Repositories Extension - read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-repositories-extension.html
        intellijPlatform {
            defaultRepositories()
        }
    }
}
