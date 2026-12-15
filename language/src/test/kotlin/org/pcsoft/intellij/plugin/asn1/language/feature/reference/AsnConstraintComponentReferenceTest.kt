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

/**
 * Tests for [AsnConstraintComponentReference] and the references to values and items written inside constraints.
 */
class AsnConstraintComponentReferenceTest : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: a component named in `WITH COMPONENTS`, also in a nested one, is renamed at its declaration.
     * Expected: the name in the constraint is renamed along with it.
     */
    fun testRenameComponent() {
        myFixture.configureByText(
            "test.asn",
            module("x SEQUENCE { in<caret>ner INTEGER } (WITH COMPONENTS { inner (1) }) ::= { inner 1 }"),
        )

        myFixture.renameElementAtCaret("deep")

        myFixture.checkResult(module("x SEQUENCE { deep INTEGER } (WITH COMPONENTS { deep (1) }) ::= { deep 1 }"))
    }

    /**
     * Use case: a value used only as the bound of a constraint is renamed.
     * Expected: the reference inside the constraint is renamed, and the value does not count as unused.
     */
    fun testRenameValueUsedInConstraint() {
        myFixture.configureByText(
            "test.asn",
            module("to<caret>p INTEGER ::= 9 x INTEGER (0..top) ::= 1 y UTF8String (SIZE (1..top)) ::= \"a\""),
        )
        val unused = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING }
            .map { it.text }
        assertFalse("top" in unused)

        myFixture.renameElementAtCaret("limit")

        myFixture.checkResult(
            module("limit INTEGER ::= 9 x INTEGER (0..limit) ::= 1 y UTF8String (SIZE (1..limit)) ::= \"a\""),
        )
    }

    /**
     * Use case: a component that is only named in a constraint.
     * Expected: it does not count as unused.
     */
    fun testComponentUsedInConstraintOnly() {
        myFixture.configureByText(
            "test.asn",
            module("x SEQUENCE { a INTEGER OPTIONAL } (WITH COMPONENTS { ..., a ABSENT }) ::= { }"),
        )

        // The structure written out in the value assignment is a weak warning of its own (extract it as a type).
        val unused = myFixture.doHighlighting()
            .filter { it.severity == HighlightSeverity.WEAK_WARNING && it.text != "SEQUENCE" }

        assertEquals(listOf("x"), unused.map { it.text })
    }

    /**
     * Use case: completion variants of a partially typed component name.
     * Expected: the reference offers the declared components and an unknown name resolves to nothing.
     */
    fun testResolveAndVariants() {
        myFixture.configureByText(
            "test.asn",
            module("x CHOICE { one INTEGER, two INTEGER } (WITH COMPONENTS { on<caret>x }) ::= one: 1"),
        )
        val element = myFixture.file.findElementAt(myFixture.caretOffset)!!.parent

        val reference = AsnConstraintComponentReference(element)

        assertNull(reference.resolve())
        assertEquals(listOf("one", "two"), reference.variants.toList())
    }
}
