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

import com.intellij.psi.PsiNamedElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnDefinedValueReference]: resolving a `definedValue` (X.680 clause 13.9, e.g. the "x" in
 * "name(x)") to the `valueAssignment` of the same name declared in the same module, its auto-completion
 * variants and its rename support.
 */
class AsnDefinedValueReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: a named bit's bit position given as a reference to an `INTEGER` value assignment.
     * Expected: the reference resolves to that `valueAssignment`.
     */
    fun testResolveToIntegerValueAssignment() {
        myFixture.configureByText(
            "test.asn",
            module("maxBit INTEGER ::= 3 flags BIT STRING { urgent(<caret>maxBit) } ::= '0'B"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        val target = reference.resolve()
        assertNotNull(target)
        assertEquals(AsnTypes.VALUE_ASSIGNMENT, target?.node?.elementType)
        assertEquals("maxBit", (target as? PsiNamedElement)?.name)
    }

    /**
     * Use case: a bit position that references a name not declared anywhere in the module.
     * Expected: the reference does not resolve.
     */
    fun testUnresolvedReference() {
        myFixture.configureByText(
            "test.asn",
            module("flags BIT STRING { urgent(<caret>unknown) } ::= '0'B"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        assertNull(reference.resolve())
    }

    /**
     * Use case: a bit position that references a value assignment whose declared type is not `INTEGER`.
     * Expected: the reference reports its target as not being an `INTEGER`.
     */
    fun testWrongTargetKind() {
        myFixture.configureByText(
            "test.asn",
            module("notANumber REAL ::= 3.14 flags BIT STRING { urgent(<caret>notANumber) } ::= '0'B"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion() as AsnDefinedValueReference
        assertFalse(reference.isTargetInteger())
    }

    /**
     * Use case: the declared name of an `INTEGER` value assignment is renamed.
     * Expected: the usage site inside the parentheses of the bit position is renamed along with the declaration.
     */
    fun testRenamePropagatesToUsage() {
        myFixture.configureByText(
            "test.asn",
            module("<caret>maxBit INTEGER ::= 3 flags BIT STRING { urgent(maxBit) } ::= '0'B"),
        )
        myFixture.renameElementAtCaret("limit")
        assertEquals(
            module("limit INTEGER ::= 3 flags BIT STRING { urgent(limit) } ::= '0'B"),
            myFixture.file.text,
        )
    }

    /**
     * Use case: completion directly behind the opening `(` of a named bit's bit position.
     * Expected: only the names of `INTEGER` value assignments declared in the module are offered, not a value
     * assignment of another type.
     */
    fun testCompletionOffersOnlyIntegerValueAssignments() {
        myFixture.configureByText(
            "test.asn",
            module("maxBit INTEGER ::= 3 notANumber REAL ::= 3.14 flags BIT STRING { urgent(<caret>) } ::= '0'B"),
        )
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings ?: emptyList()
        assertContainsElements(items, "maxBit")
        assertDoesntContain(items, listOf("notANumber"))
    }
}
