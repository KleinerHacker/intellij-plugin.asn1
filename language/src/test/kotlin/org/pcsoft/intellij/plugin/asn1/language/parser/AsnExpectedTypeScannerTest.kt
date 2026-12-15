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

import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Tests for [AsnExpectedTypeScanner] with types that are named by type assignments: the type of the value at a
 * position is found over any number of references (shown with five), in front of and behind the declaration, in
 * recursive types and in files with several modules; the `::=` of a type assignment is no value position.
 */
class AsnExpectedTypeScannerTest : BasePlatformTestCase() {
    private fun chain(first: String, levels: Int): String =
        "TypeA ::= $first " + (1 until levels).joinToString(" ") { "Type${'A' + it} ::= Type${'A' + it - 1}" }

    /** The type of the value that starts at `<caret>` in [text], `null` if there is none. */
    private fun typeAt(text: String): AsnExpectedType? {
        myFixture.configureByText(AsnFileType, text)
        val position: PsiElement = checkNotNull(myFixture.file.findElementAt(myFixture.caretOffset))
        return AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(position))
    }

    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    /**
     * Use case: the value of a value assignment typed with the end of a chain of one to five type assignments.
     * Expected: the builtin type of the value is the one written at the start of the chain, at every level.
     */
    fun testBuiltinTypeThroughFiveLevels() {
        for (levels in 1..5) {
            val type = typeAt(module("${chain("INTEGER", levels)} x Type${'A' + levels - 1} ::= <caret>1"))
            assertEquals("levels $levels", AsnBuiltinType.INTEGER, type?.builtinType)
        }
    }

    /**
     * Use case: an enumeration, a structure and a bit string at the start of a chain of five levels.
     * Expected: the names declared in the braces are found.
     */
    fun testDeclaredNamesThroughFiveLevels() {
        val cases = mapOf(
            "ENUMERATED { red, green }" to listOf("red", "green"),
            "SEQUENCE { name UTF8String, age INTEGER }" to listOf("name", "age"),
            "CHOICE { text UTF8String, number INTEGER }" to listOf("text", "number"),
            "BIT STRING { read(0), write(1) }" to listOf("read", "write"),
        )
        for ((written, names) in cases) {
            val type = typeAt(module("${chain(written, 5)} x TypeE ::= <caret>1"))
            assertEquals(written, names, type?.declaredNames)
        }
    }

    /**
     * Use case: a list type reached through five levels.
     * Expected: the type is a list, its element type is the one written in the list, and the element name is known.
     */
    fun testListThroughFiveLevels() {
        val type = typeAt(module("${chain("SEQUENCE OF item INTEGER", 5)} x TypeE ::= <caret>{ 1 }"))
        assertEquals(AsnBuiltinType.SEQUENCE_OF, type?.builtinType)
        assertEquals("item", type?.elementName)
        assertEquals(AsnBuiltinType.INTEGER, type?.elementType?.builtinType)
    }

    /**
     * Use case: the type is used in front of its declaration, and the value of a component of a type that is only
     * named.
     * Expected: the type is found regardless of the order, and a named component resolves its own type.
     */
    fun testForwardReferenceAndComponent() {
        val forward = typeAt(module("x TypeB ::= <caret>1 TypeB ::= TypeA TypeA ::= BOOLEAN"))
        assertEquals(AsnBuiltinType.BOOLEAN, forward?.builtinType)
        val inner = typeAt(module("P ::= SEQUENCE { n INTEGER, f BOOLEAN } Q ::= P x Q ::= { f <caret>TRUE }"))
        assertEquals(AsnBuiltinType.BOOLEAN, inner?.builtinType)
    }

    /**
     * Use case: a type that contains itself as its element type, `Tree ::= SEQUENCE OF Tree`.
     * Expected: the types are built on demand, so any depth can be asked for without an endless loop.
     */
    fun testRecursiveElementType() {
        var type = typeAt(module("Tree ::= SEQUENCE OF Tree x Tree ::= <caret>{ { } }"))
        repeat(20) {
            assertEquals(AsnBuiltinType.SEQUENCE_OF, type?.builtinType)
            type = type?.elementType
        }
    }

    /**
     * Use case: type assignments that refer to each other in a ring, and to themselves.
     * Expected: no exception and no builtin type, so nothing is checked against it.
     */
    fun testCyclesAreNoType() {
        for (body in listOf("A ::= B B ::= A x A ::= <caret>1", "A ::= A x A ::= <caret>1")) {
            assertNull(body, typeAt(module(body))?.builtinType)
        }
    }

    /**
     * Use case: a reference to a name no type assignment declares.
     * Expected: no builtin type is found, without exception.
     */
    fun testUnresolvedReference() {
        assertNull(typeAt(module("x Missing ::= <caret>1"))?.builtinType)
    }

    /**
     * Use case: the position behind the `::=` of a type assignment itself.
     * Expected: it is no value position, so no value type is returned, whatever follows.
     */
    fun testAssignOfTypeAssignmentIsNoValuePosition() {
        assertNull(typeAt(module("A ::= <caret>INTEGER")))
        assertNull(typeAt(module("A ::= INTEGER B ::= <caret>A")))
        assertNull(typeAt(module("A ::= SEQUENCE OF name <caret>INTEGER")))
    }

    /**
     * Use case: two modules in one file declare the same type name differently.
     * Expected: every value is typed by the type assignment of its own module.
     */
    fun testSeveralModules() {
        val text = "M DEFINITIONS ::= BEGIN T ::= INTEGER END " +
            "N DEFINITIONS ::= BEGIN T ::= BOOLEAN x T ::= <caret>TRUE END"
        assertEquals(AsnBuiltinType.BOOLEAN, typeAt(text)?.builtinType)
        val first = "M DEFINITIONS ::= BEGIN T ::= INTEGER y T ::= <caret>1 END " +
            "N DEFINITIONS ::= BEGIN T ::= BOOLEAN END"
        assertEquals(AsnBuiltinType.INTEGER, typeAt(first)?.builtinType)
    }

    /**
     * Use case: a chain of 200 type assignments in front of a value.
     * Expected: it is followed completely without a stack overflow.
     */
    fun testVeryLongChain() {
        val body = "T0 ::= INTEGER " + (1 until 200).joinToString(" ") { "T$it ::= T${it - 1}" }
        assertEquals(AsnBuiltinType.INTEGER, typeAt(module("$body x T199 ::= <caret>1"))?.builtinType)
    }
}
