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

// :resources — the icons and localized texts shared by :language and :plugin. MUST NEVER depend on either of them.
plugins {
    id("asn1.platform-module")
    id("org.jetbrains.dokka") version "2.3.0"
    id("org.jetbrains.kotlinx.kover") version "0.9.11"
}

// Coverage is measured from `test` only, see :language/build.gradle.kts.
kover {
    currentProject {
        instrumentation {
            disabledForTestTasks.addAll("developerTest", "integrationTest")
        }
    }
}
