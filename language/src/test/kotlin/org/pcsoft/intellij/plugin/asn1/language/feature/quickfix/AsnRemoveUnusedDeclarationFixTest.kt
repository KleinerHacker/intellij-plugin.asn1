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

package org.pcsoft.intellij.plugin.asn1.language.feature.quickfix

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.PluginBundle

/**
 * Tests for [AsnRemoveUnusedDeclarationFix]: removing an unused `valueAssignment`, `namedBit`, `enumerationItem`
 * or `componentType`, together with whichever neighboring comma separated it from the rest of its list.
 */
class AsnRemoveUnusedDeclarationFixTest : BasePlatformTestCase() {
    private fun applyFirstFix(text: String): String {
        myFixture.configureByText("test.asn", text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes()
            .first { it.text == PluginBundle.message("quickfix.declaration.remove-unused") }
        myFixture.launchAction(fix)
        return myFixture.file.text
    }

    /**
     * Use case: the first of three named bits is unused; a trailing, unrelated value assignment references the
     * owning value assignment's own name by a bit position of its own, so that name is not itself unused too -
     * otherwise both it and the named bit would be reported, and removing "the first" unused declaration would
     * remove the whole value assignment instead of just the named bit this test means to exercise.
     * Expected: it is removed together with its own trailing comma, the remaining two keep their own separator.
     */
    fun testUnusedFirstEntryIsRemovedWithTrailingComma() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x BIT STRING { a(0), b(1), c(2) } ::= { b, c } y BIT STRING { r(x) } ::= '0'B END",
        )
        assertTrue(result.contains("{ b(1), c(2) }"))
    }

    /**
     * Use case: the middle one of three enumeration items is unused; a trailing, unrelated value assignment
     * references the owning value assignment's own name, for the same reason as above.
     * Expected: it is removed together with its own trailing comma, the first and last item end up adjacent.
     */
    fun testUnusedMiddleEntryIsRemovedWithTrailingComma() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x ENUMERATED { a, b, c } ::= a y BIT STRING { r(x) } ::= '0'B END",
        )
        assertTrue(result.contains("{ a, c }"))
    }

    /**
     * Use case: the last of two `SEQUENCE` components is unused (left `OPTIONAL` so it is not also reported as a
     * missing mandatory component); a trailing, unrelated value assignment references the owning value
     * assignment's own name, for the same reason as above.
     * Expected: it is removed together with the comma that precedes it, not a trailing one (there is none).
     */
    fun testUnusedLastEntryIsRemovedWithLeadingComma() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x SEQUENCE { a INTEGER, b INTEGER OPTIONAL } ::= { a -1 } " +
                "y BIT STRING { r(x) } ::= '0'B END",
        )
        assertTrue(result.contains("{ a INTEGER }"))
    }

    /**
     * Use case: a `SEQUENCE` with a single, unused `OPTIONAL` component, the only entry of its component list,
     * left out of its value (the empty `{ }` form); a trailing, unrelated value assignment references the
     * owning value assignment's own name, for the same reason as above.
     * Expected: it is removed on its own, with no comma to consider at all, leaving an empty component list.
     */
    fun testUnusedOnlyEntryIsRemovedWithoutComma() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN x SEQUENCE { b INTEGER OPTIONAL } ::= { } y BIT STRING { r(x) } ::= '0'B END",
        )
        assertTrue(result.contains("SEQUENCE { }"))
    }

    /**
     * Use case: an unused top level `valueAssignment`, which sits directly in the `moduleBody` with no separator
     * of its own.
     * Expected: it is removed on its own, the other value assignment is left untouched.
     */
    fun testUnusedValueAssignmentIsRemovedWithoutComma() {
        val result = applyFirstFix(
            "M DEFINITIONS ::= BEGIN unused INTEGER ::= 3 x BIT STRING { a(0) } ::= '0'B END",
        )
        assertFalse(result.contains("unused"))
        assertTrue(result.contains("x BIT STRING { a(0) } ::= '0'B"))
    }
}
