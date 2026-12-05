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

import com.intellij.lang.ASTNode
import com.intellij.lang.PsiBuilderFactory
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the named bit list as a rule of its own (`namedBitList`, X.680 clause 22.1), parsed without any
 * module around it.
 */
class AsnNamedBitListTest : BasePlatformTestCase() {
    private fun parseValue(text: String): ASTNode {
        val definition = AsnParserDefinition()
        val builder = PsiBuilderFactory.getInstance().createBuilder(definition, definition.createLexer(project), text)
        return AsnParser().parse(AsnTypes.NAMED_BIT_LIST, builder)
    }

    private fun count(node: ASTNode, type: IElementType): Int =
        (if (node.elementType == type) 1 else 0) + node.getChildren(null).sumOf { count(it, type) }

    private fun errors(node: ASTNode): Int = count(node, TokenType.ERROR_ELEMENT)

    private fun assertValid(text: String): ASTNode {
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals("Unexpected error in: $text", 0, errors(node))
        assertEquals(1, count(node, AsnTypes.NAMED_BIT_LIST))
        return node
    }

    /**
     * Use case: a named bit list with a literal bit number for every entry.
     * Expected: one `namedBit` per entry, no error.
     */
    fun testLiteralBitNumbers() {
        val node = assertValid("{ urgent(0), active(1), locked(7) }")
        assertEquals(3, count(node, AsnTypes.NAMED_BIT))
    }

    /**
     * Use case: a named bit list with a single entry.
     * Expected: one `namedBit`, no comma, no error.
     */
    fun testSingleEntry() {
        val node = assertValid("{ urgent(0) }")
        assertEquals(1, count(node, AsnTypes.NAMED_BIT))
        assertEquals(0, count(node, AsnTypes.COMMA))
    }

    /**
     * Use case: a bit number given as a defined value instead of a literal number.
     * Expected: the `bitNumber` resolves structurally to a `definedValue`, no error.
     */
    fun testDefinedValueBitNumber() {
        val node = assertValid("{ urgent(maxBit) }")
        assertEquals(1, count(node, AsnTypes.DEFINED_VALUE))
    }

    /**
     * Use case: every prefix of a complete named bit list, typed character by character.
     * Expected: no exception, the tree covers exactly that prefix.
     */
    fun testEveryPrefixParsesWithoutException() {
        val text = "{ urgent(0), active(1) }"
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val node = parseValue(prefix)
            assertEquals(prefix, node.text)
        }
    }

    /**
     * Use case: an empty list, a comment only, and an opening brace only.
     * Expected: no exception, the tree covers the whole text.
     */
    fun testEmptyAndIncompleteInput() {
        for (text in listOf("", "-- only a comment", "{")) {
            val node = parseValue(text)
            assertEquals(text, node.text)
        }
    }

    /**
     * Use case: the input ends in the middle of a block comment, inside the list.
     * Expected: no exception, the tree covers the whole text.
     */
    fun testTextEndingInsideComment() {
        val text = "{ urgent(0) /* open"
        val node = parseValue(text)
        assertEquals(text, node.text)
    }

    /**
     * Use case: the comma between two named bits is missing.
     * Expected: exactly one error (the missing separator), both named bits still parse, the whole text is
     * covered - the missing comma must not desync the rest of the list into unrelated junk.
     */
    fun testMissingCommaBetweenNamedBits() {
        val text = "{ urgent(0) active(1) }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_BIT))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: a superfluous comma directly in front of the closing brace.
     * Expected: exactly one error (the trailing separator), both named bits still parse, the whole text is
     * covered.
     */
    fun testTrailingCommaBeforeClosingBrace() {
        val text = "{ urgent(0), active(1), }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_BIT))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: several commas in a row between two named bits.
     * Expected: one error per superfluous comma beyond the first, both named bits still parse, the whole
     * text is covered.
     */
    fun testMultipleCommasInARowBetweenNamedBits() {
        val text = "{ urgent(0), , , active(1) }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_BIT))
        assertEquals(2, errors(node))
    }

    /**
     * Use case: several commas in a row directly in front of the closing brace.
     * Expected: one error per trailing comma, both named bits still parse, the whole text is covered.
     */
    fun testMultipleTrailingCommasBeforeClosingBrace() {
        val text = "{ urgent(0), active(1), , , }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_BIT))
        assertEquals(3, errors(node))
    }
}
