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

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnNamedBitValueReference]: resolving a `namedBitValueRef` to the `namedBit` declared in the named
 * bit list of the value's own type notation, its auto-completion variants and its rename support.
 */
class AsnNamedBitValueReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: a reference to a named bit declared inline in the same value assignment's type notation.
     * Expected: the reference resolves to the `namedBit` declaration of the same name.
     */
    fun testResolveToOwnNamedBitList() {
        myFixture.configureByText(
            "test.asn",
            module("flags BIT STRING { urgent(0), active(1) } ::= { <caret>urgent, active }"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        val target = reference.resolve()
        assertNotNull(target)
        assertEquals(AsnTypes.NAMED_BIT, target?.node?.elementType)
        assertEquals("urgent(0)", target?.text)
    }

    /**
     * Use case: a name used in the value that is not declared in the named bit list.
     * Expected: the reference does not resolve.
     */
    fun testUnresolvedReference() {
        myFixture.configureByText(
            "test.asn",
            module("flags BIT STRING { urgent(0) } ::= { <caret>unknown }"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion()
        assertNull(reference.resolve())
    }

    /**
     * Use case: a named bit value list used on a value assignment whose type is not `BIT STRING`.
     * Expected: the reference reports its owner as not being a `BIT STRING`, regardless of whether the name
     * happens to be declared anywhere.
     */
    fun testWrongOwnerKind() {
        myFixture.configureByText(
            "test.asn",
            module("flags OCTET STRING ::= { <caret>urgent }"),
        )
        val reference = myFixture.getReferenceAtCaretPositionWithAssertion() as AsnNamedBitValueReference
        assertFalse(reference.isOwnerBitString())
    }

    /**
     * Use case: auto-completion inside a named bit value list.
     * Expected: exactly the names declared in the value's own named bit list are offered.
     */
    fun testCompletionOffersOwnNamedBits() {
        myFixture.configureByText(
            "test.asn",
            module("flags BIT STRING { urgent(0), active(1) } ::= { <caret> }"),
        )
        myFixture.completeBasic()
        val items = myFixture.lookupElementStrings ?: emptyList()
        assertContainsElements(items, "urgent", "active")
    }

    /**
     * Use case: the declared name of a named bit is renamed.
     * Expected: the usage site in the named bit value list is renamed along with the declaration.
     */
    fun testRenamePropagatesToUsage() {
        myFixture.configureByText(
            "test.asn",
            module("flags BIT STRING { <caret>urgent(0), active(1) } ::= { urgent, active }"),
        )
        myFixture.renameElementAtCaret("critical")
        assertEquals(
            module("flags BIT STRING { critical(0), active(1) } ::= { critical, active }"),
            myFixture.file.text,
        )
    }
}
