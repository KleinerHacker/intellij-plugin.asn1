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

// :language — the ASN.1 language itself (lexer, parser, PSI, syntax highlighting and language related editor
// features). MUST NEVER depend on :plugin. Carries its own descriptor fragment (META-INF/asn-1-language.xml).
plugins {
    id("asn1.platform-module")
    // Grammar-Kit sub plugin of the IntelliJ Platform Gradle Plugin (on the classpath through buildSrc, so it takes
    // the same version). Replaces the archived standalone plugin org.jetbrains.grammarkit, which scanned every bundled
    // plugin of the target IDE on each configuration cache miss and stalled the build for minutes.
    id("org.jetbrains.intellij.platform.grammarkit")
    id("org.jetbrains.dokka") version "2.3.0"
    id("org.jetbrains.kotlinx.kover") version "0.9.11"
}

// Coverage is measured from `test`, which runs everything. Without this Kover's report tasks — and through
// `koverVerify` the whole `check`/`build` lifecycle — would additionally pull in developerTest and
// integrationTest, running every test three times concurrently. See asn1.platform-module.gradle.kts.
kover {
    currentProject {
        instrumentation {
            disabledForTestTasks.addAll("developerTest", "integrationTest")
        }
    }
    // Generated lexer, parser, element type holder and PSI implementations are not subject to coverage.
    reports {
        filters {
            excludes {
                classes(
                    "org.pcsoft.intellij.plugin.asn1.language.parser.AsnParser",
                    "org.pcsoft.intellij.plugin.asn1.language.parser._AsnLexer",
                    "org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes*",
                    "org.pcsoft.intellij.plugin.asn1.language.parser.psi.impl.*",
                )
            }
        }
    }
}

dependencies {
    // Icons and localized texts, shared with :plugin. Declared in a configuration of its own which
    // `implementation` extends, NOT in `implementation` directly: the IntelliJ Platform Gradle Plugin would request
    // a different variant of the project than :plugin does, and the two cannot be resolved together.
    val resourcesLibrary = configurations.create("resourcesLibrary") {
        isCanBeConsumed = false
        isCanBeResolved = false
    }
    configurations.implementation.get().extendsFrom(resourcesLibrary)
    add(resourcesLibrary.name, project(":resources"))

    // Reads the object identifier registry (oid/oid-registry.yaml) into the Kotlin data classes.
    implementation(libs.jackson.yaml)
    implementation(libs.jackson.kotlin)
    testImplementation(libs.json.schema.validator)
}

val parsingRoot = "src/main/resources/parsing"

// The generators of the Grammar-Kit sub plugin. Each one exclusively owns its default output root below
// build/generated/sources, so both may purge stale files without touching the output of the other. The packages
// come from the sources themselves: the package declaration of the lexer and the parserClass/psiPackage
// attributes of the grammar.
tasks {
    generateParser {
        description = "Generates the ASN.1 parser and PSI classes from AsnGrammar.bnf"
        sourceFile.set(layout.projectDirectory.file("$parsingRoot/AsnGrammar.bnf"))
    }

    generateLexer {
        description = "Generates the ASN.1 lexer from AsnLexer.flex"
        sourceFile.set(layout.projectDirectory.file("$parsingRoot/AsnLexer.flex"))
    }
}

// Registering the tasks themselves as source directories also makes every compilation depend on them.
sourceSets.main {
    java.srcDir(tasks.generateLexer)
    java.srcDir(tasks.generateParser)
}
