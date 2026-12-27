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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnFileType

/**
 * Tests for the warning on type assignments that have no finite value (X.680 clause 3.6.55).
 */
class AsnFiniteValueAnnotatorTest : BasePlatformTestCase() {
    private fun warned(body: String): List<String> {
        val text = "M DEFINITIONS ::= BEGIN $body END"
        myFixture.configureByText(AsnFileType, text)
        val message = AsnBundle.message("annotator.type-assignment.no-finite-value")
        return myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WARNING && it.description == message }
            .sortedBy { it.startOffset }
            .map { text.substring(it.startOffset, it.endOffset) }
    }

    /**
     * Use case: recursion that no value can ever leave: a mandatory component, a choice without a way out, a ring of
     * two types, a nested structure and a list that needs at least one element.
     * Expected: the name of every affected type assignment is warned.
     */
    fun testTypesWithoutFiniteValue() {
        assertEquals(listOf("A"), warned("A ::= SEQUENCE { next A }"))
        assertEquals(listOf("A"), warned("A ::= CHOICE { a A }"))
        assertEquals(listOf("A", "B"), warned("A ::= SEQUENCE { b B } B ::= SET { a A }"))
        assertEquals(listOf("A"), warned("A ::= SEQUENCE { inner SEQUENCE { next [0] A } }"))
        assertEquals(listOf("A"), warned("A ::= SEQUENCE SIZE (1..MAX) OF A"))
        assertEquals(listOf("A"), warned("A ::= SET (SIZE (2)) OF A"))
        assertEquals(listOf("A", "B"), warned("A ::= SEQUENCE { next A } B ::= A"))
    }

    /**
     * Use case: recursion with a way out: an `OPTIONAL` or `DEFAULT` component, a list that may be empty, a choice
     * with another alternative, and types the check cannot judge (unresolved, alias cycle).
     * Expected: no warning.
     */
    fun testTypesWithFiniteValue() {
        for (body in listOf(
            "A ::= SEQUENCE { next A OPTIONAL }",
            "A ::= SEQUENCE { next A DEFAULT {} }",
            "A ::= SEQUENCE OF A",
            "A ::= SEQUENCE SIZE (0..5) OF A",
            "A ::= SET SIZE (1..5) OF INTEGER",
            "A ::= CHOICE { leaf NULL, node A }",
            "A ::= CHOICE { node SEQUENCE { left A, right A }, leaf INTEGER }",
            "A ::= SEQUENCE { a Missing }",
            "A ::= SEQUENCE { b B } B ::= B",
            "A ::= INTEGER B ::= SEQUENCE { x A, y A }",
        )) {
            assertEquals(body, emptyList<String>(), warned(body))
        }
    }
}
