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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Tests for the quick fixes in connection with type assignments: removing an unused type assignment and adding the
 * missing mandatory components of a value whose type only names a structure, over several levels.
 */
class AsnTypeAssignmentFixesTest : BasePlatformTestCase() {
    private fun apply(text: String, key: String): String {
        myFixture.configureByText("test.asn", text)
        myFixture.doHighlighting()
        val fix = myFixture.getAllQuickFixes().first { it.text == AsnBundle.message(key) }
        myFixture.launchAction(fix)
        return myFixture.file.text
    }

    /**
     * Use case: a type assignment that no type reference uses, between used ones.
     * Expected: only the unused type assignment is removed, the others and the module stay.
     */
    fun testUnusedTypeAssignmentIsRemoved() {
        val result = apply(
            "M DEFINITIONS ::= BEGIN Used ::= INTEGER Unused ::= BOOLEAN x Used ::= 1 END",
            "quickfix.declaration.remove-unused",
        )
        assertFalse(result.contains("Unused"))
        assertTrue(result.contains("Used ::= INTEGER"))
        assertTrue(result.contains("x Used ::= 1"))
    }

    /**
     * Use case: an unused type assignment that spans several lines and has a comment in front.
     * Expected: its whole text is removed, the comment of the neighbor stays.
     */
    fun testUnusedMultiLineTypeAssignmentIsRemoved() {
        val result = apply(
            "M DEFINITIONS ::= BEGIN\n  Used ::= INTEGER\n  Unused ::= SEQUENCE {\n    a INTEGER\n  }\n  x Used ::= 1 -- keep\nEND",
            "quickfix.declaration.remove-unused",
        )
        assertFalse(result.contains("Unused"))
        assertFalse(result.contains("a INTEGER"))
        assertTrue(result.contains("-- keep"))
    }

    /**
     * Use case: a value of a structure that is only named, through three levels, misses a mandatory component.
     * Expected: the fix appends the missing component with its placeholder.
     */
    fun testMissingMandatoryThroughReferences() {
        val result = apply(
            "M DEFINITIONS ::= BEGIN P ::= SEQUENCE { a INTEGER, b BOOLEAN } Q ::= P R ::= Q x R ::= { a -1 } END",
            "quickfix.named-value-list.add-missing-mandatory",
        )
        assertTrue(result, result.contains("{ a -1, b FALSE }"))
    }

    /**
     * Use case: a nested component whose own type is a type assignment of a structure is missing.
     * Expected: the nested structure is filled in completely through the reference.
     */
    fun testMissingNestedComponentOfReferencedType() {
        val result = apply(
            "M DEFINITIONS ::= BEGIN I ::= SEQUENCE { a INTEGER, b UTF8String } P ::= SEQUENCE { inner I } x P ::= { } END",
            "quickfix.named-value-list.add-missing-mandatory",
        )
        assertTrue(result, result.contains("inner"))
        assertTrue(result, result.contains("a 0"))
    }
}
