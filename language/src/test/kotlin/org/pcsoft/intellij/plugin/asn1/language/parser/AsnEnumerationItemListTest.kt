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
 * Tests for the enumeration item list as a rule of its own (`enumerationItemList`, X.680 clause 20), parsed
 * without any module around it.
 */
class AsnEnumerationItemListTest : BasePlatformTestCase() {
    private fun parseValue(text: String): ASTNode {
        val definition = AsnParserDefinition()
        val builder = PsiBuilderFactory.getInstance().createBuilder(definition, definition.createLexer(project), text)
        return AsnParser().parse(AsnTypes.ENUMERATION_ITEM_LIST, builder)
    }

    private fun count(node: ASTNode, type: IElementType): Int =
        (if (node.elementType == type) 1 else 0) + node.getChildren(null).sumOf { count(it, type) }

    private fun errors(node: ASTNode): Int = count(node, TokenType.ERROR_ELEMENT)

    private fun assertValid(text: String): ASTNode {
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals("Unexpected error in: $text", 0, errors(node))
        assertEquals(1, count(node, AsnTypes.ENUMERATION_ITEM_LIST))
        return node
    }

    /**
     * Use case: an enumeration with items that have no explicit value.
     * Expected: one `enumerationItem` per entry, no `enumerationValue`, no error.
     */
    fun testItemsWithoutValue() {
        val node = assertValid("{ yes, no }")
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(0, count(node, AsnTypes.ENUMERATION_VALUE))
    }

    /**
     * Use case: an enumeration with a literal value for every entry.
     * Expected: one `enumerationItem` per entry, each with its own `enumerationValue`, no error.
     */
    fun testLiteralValues() {
        val node = assertValid("{ yes(1), no(2) }")
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(2, count(node, AsnTypes.ENUMERATION_VALUE))
    }

    /**
     * Use case: an enumeration mixing items with and without an explicit value.
     * Expected: no error, exactly the items with a value have an `enumerationValue`.
     */
    fun testMixedValues() {
        val node = assertValid("{ yes(1), no, maybe(3) }")
        assertEquals(3, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(2, count(node, AsnTypes.ENUMERATION_VALUE))
    }

    /**
     * Use case: a value given as a defined value instead of a literal number.
     * Expected: the `enumerationValue` resolves structurally to a `definedValue`, no error.
     */
    fun testDefinedValue() {
        val node = assertValid("{ yes(maxValue) }")
        assertEquals(1, count(node, AsnTypes.DEFINED_VALUE))
    }

    /**
     * Use case: an enumeration with a single entry.
     * Expected: one `enumerationItem`, no comma, no error.
     */
    fun testSingleEntry() {
        val node = assertValid("{ yes }")
        assertEquals(1, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(0, count(node, AsnTypes.COMMA))
    }

    /**
     * Use case: every prefix of a complete enumeration item list, typed character by character.
     * Expected: no exception, the tree covers exactly that prefix.
     */
    fun testEveryPrefixParsesWithoutException() {
        val text = "{ yes(1), no(2) }"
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
        val text = "{ yes /* open"
        val node = parseValue(text)
        assertEquals(text, node.text)
    }

    /**
     * Use case: the comma between two enumeration items is missing.
     * Expected: exactly one error (the missing separator), both items still parse, the whole text is covered
     * - the missing comma must not desync the rest of the list into unrelated junk.
     */
    fun testMissingCommaBetweenItems() {
        val text = "{ yes no }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: a superfluous comma directly in front of the closing brace.
     * Expected: exactly one error (the trailing separator), both items still parse, the whole text is covered.
     */
    fun testTrailingCommaBeforeClosingBrace() {
        val text = "{ yes, no, }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: several commas in a row between two enumeration items.
     * Expected: one error per superfluous comma beyond the first, both items still parse, the whole text is
     * covered.
     */
    fun testMultipleCommasInARowBetweenItems() {
        val text = "{ yes, , , no }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(2, errors(node))
    }

    /**
     * Use case: several commas in a row directly in front of the closing brace.
     * Expected: one error per trailing comma, both items still parse, the whole text is covered.
     */
    fun testMultipleTrailingCommasBeforeClosingBrace() {
        val text = "{ yes, no, , , }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.ENUMERATION_ITEM))
        assertEquals(3, errors(node))
    }
}
