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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Tests for the completion of tags by [AsnCompletionContributor]: the class behind `[`, the mode behind `]` and the
 * builtin types behind a tag.
 */
class AsnTagCompletionTest : BasePlatformTestCase() {
    private val classes = listOf("APPLICATION", "PRIVATE", "UNIVERSAL")

    private val modes = listOf("IMPLICIT", "EXPLICIT")

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun complete(body: String): List<String> {
        myFixture.configureByText("test.asn", module(body))
        myFixture.completeBasic()
        return myFixture.lookupElementStrings.orEmpty()
    }

    /**
     * Use case: completion directly behind the opening bracket of a tag, of a value assignment and of a component.
     * Expected: the three tag classes are offered, no mode.
     */
    fun testClassesBehindOpeningBracket() {
        for (body in listOf("x [<caret>", "x [<caret>0] INTEGER ::= 1", "x SEQUENCE { a [<caret>")) {
            val items = complete(body)
            assertContainsElements(body, items, classes)
            assertDoesntContain(body, items, modes)
        }
    }

    /**
     * Use case: a class keyword is started behind `[`.
     * Expected: the only matching class is completed directly.
     */
    fun testClassPrefixIsCompleted() {
        myFixture.configureByText("test.asn", module("x [APP<caret> 1] INTEGER ::= 1"))
        myFixture.completeBasic()
        myFixture.checkResult(module("x [APPLICATION<caret> 1] INTEGER ::= 1"))
    }

    /**
     * Use case: completion behind the closing bracket of a tag.
     * Expected: both modes are offered together with the builtin types, but no class.
     */
    fun testModesAndTypesBehindClosingBracket() {
        val items = complete("x [APPLICATION 1] <caret>")
        assertContainsElements(items, modes)
        assertContainsElements(items, "INTEGER", "SEQUENCE")
        assertDoesntContain(items, classes)
    }

    /**
     * Use case: completion behind the mode of a tag, also in a component and the element type of a collection.
     * Expected: the builtin types are offered, no mode and no class again.
     */
    fun testTypesBehindMode() {
        for (body in listOf("x [0] IMPLICIT <caret>", "x SEQUENCE { a [0] EXPLICIT <caret> }", "x SEQUENCE OF [1] <caret>")) {
            val items = complete(body)
            assertContainsElements(body, items, "INTEGER", "BOOLEAN")
            assertDoesntContain(body, items, classes)
        }
        assertDoesntContain(complete("x [0] IMPLICIT <caret>"), modes)
    }

    /**
     * Use case: completion at positions that only look like a tag: behind a number inside a tag and inside a comment
     * behind `[`.
     * Expected: no class and no mode is offered.
     */
    fun testNotOfferedElsewhere() {
        assertDoesntContain(complete("x [0 <caret>"), classes + modes)
        assertDoesntContain(complete("x INTEGER ::= 1 -- [<caret>"), classes)
    }
}
