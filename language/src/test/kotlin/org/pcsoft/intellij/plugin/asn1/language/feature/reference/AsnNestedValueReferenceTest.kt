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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for enumeration items, named bits and value references used inside a `DEFAULT` or a nested value, where the
 * expected type is the one of the component and not the one of the surrounding value assignment.
 */
class AsnNestedValueReferenceTest : BasePlatformTestCase() {
    // AUTOMATIC TAGS: components of the same type do not clash in their tags (X.680 (07/2002) 24.5.1, 26.3, 28.3).
    private fun module(body: String) = "M DEFINITIONS AUTOMATIC TAGS ::= BEGIN $body END"

    private fun errors(body: String): List<String> {
        myFixture.configureByText("test.asn", module(body))
        return myFixture.doHighlighting()
            .filter { it.severity >= HighlightSeverity.ERROR }
            .map { "${it.description}: ${it.text}" }
    }

    /**
     * Use case: enumeration items and named bits as `DEFAULT` value, inside a `SEQUENCE` value and behind a
     * `CHOICE` alternative.
     * Expected: no error is reported.
     */
    fun testEnumerationItemsAndNamedBitsInNestedValues() {
        val body = "x SEQUENCE { " +
            "mode ENUMERATED { off, on } DEFAULT off, " +
            "flags BIT STRING { read(0), write(1) } DEFAULT { read, write }, " +
            "state ENUMERATED { idle, busy }, " +
            "rights BIT STRING { exec(0) }, " +
            "pick CHOICE { kind ENUMERATED { low, high } } " +
            "} ::= { state busy, rights { exec }, pick kind: high }"

        assertEquals(emptyList<String>(), errors(body))
    }

    /**
     * Use case: a reference inside a nested value resolves against the type of its own component.
     * Expected: the reference points to the enumeration item of that component.
     */
    fun testNestedEnumerationItemResolvesToComponentItem() {
        myFixture.configureByText(
            "test.asn",
            module("x SEQUENCE { a ENUMERATED { on }, b ENUMERATED { on } } ::= { a on, b o<caret>n }"),
        )

        val target = myFixture.getReferenceAtCaretPositionWithAssertion().resolve()

        assertNotNull(target)
        assertEquals(AsnTypes.ENUMERATION_ITEM, target!!.node.elementType)
        assertTrue(target.textOffset > myFixture.file.text.indexOf("b ENUMERATED"))
    }

    /**
     * Use case: a value assignment used by name as `DEFAULT`, inside a `SEQUENCE` value and as the value of another
     * assignment.
     * Expected: no error, and the referenced assignment is not reported as unused.
     */
    fun testValueReferenceCountsAsUsage() {
        val body = "limit INTEGER ::= 3 " +
            "x SEQUENCE { a INTEGER DEFAULT limit, b INTEGER, c INTEGER } ::= { b limit, c 1 }"

        assertEquals(emptyList<String>(), errors(body))
        val unused = AsnBundle.message("annotator.value-assignment.unused", "limit")
        assertFalse(myFixture.doHighlighting().any { it.description == unused })
    }

    /**
     * Use case: a value assignment referenced by name is renamed.
     * Expected: the reference is renamed together with the declaration.
     */
    fun testRenameUpdatesValueReference() {
        myFixture.configureByText("test.asn", module("li<caret>mit INTEGER ::= 3 x INTEGER ::= limit"))

        myFixture.renameElementAtCaret("maximum")

        myFixture.checkResult(module("maximum INTEGER ::= 3 x INTEGER ::= maximum"))
    }

    /**
     * Use case: a value assignment naming itself and a name that is declared nowhere.
     * Expected: neither resolves.
     */
    fun testUnresolvableValueReferences() {
        for (body in listOf("x INTEGER ::= <caret>x", "x INTEGER ::= <caret>missing")) {
            myFixture.configureByText("test.asn", module(body))
            assertNull(body, myFixture.getReferenceAtCaretPositionWithAssertion().resolve())
        }
    }

    /**
     * Use case: incomplete input around nested references, typed character by character.
     * Expected: highlighting never fails.
     */
    fun testEveryPrefixIsHighlightedWithoutException() {
        val text = module("x SEQUENCE { m ENUMERATED { off } DEFAULT off, f BIT STRING { r(0) } } ::= { f { r } }")
        for (length in 0..text.length) {
            myFixture.configureByText("test.asn", text.substring(0, length))
            myFixture.doHighlighting()
        }
    }
}
