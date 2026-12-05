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
 * Tests for the named value list as a rule of its own (`namedValueList`, X.680 clauses 25.8/26.6, a SEQUENCE/SET
 * value), parsed directly as its own root, without the `isNamedValueListStart` disambiguation `valueNotation`
 * otherwise applies - see [AsnValueAssignmentParserTest] for that.
 */
class AsnNamedValueListTest : BasePlatformTestCase() {
    private fun parseValue(text: String): ASTNode {
        val definition = AsnParserDefinition()
        val builder = PsiBuilderFactory.getInstance().createBuilder(definition, definition.createLexer(project), text)
        return AsnParser().parse(AsnTypes.NAMED_VALUE_LIST, builder)
    }

    private fun count(node: ASTNode, type: IElementType): Int =
        (if (node.elementType == type) 1 else 0) + node.getChildren(null).sumOf { count(it, type) }

    private fun errors(node: ASTNode): Int = count(node, TokenType.ERROR_ELEMENT)

    private fun assertValid(text: String): ASTNode {
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals("Unexpected error in: $text", 0, errors(node))
        return node
    }

    /**
     * Use case: a named value list with two entries.
     * Expected: two `namedValue`, no error.
     */
    fun testMandatoryNamedValues() {
        val node = assertValid("{ name \"Max\", age 42 }")
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE))
    }

    /**
     * Use case: a named value list with a single entry.
     * Expected: one `namedValue`, no comma, no error.
     */
    fun testSingleEntry() {
        val node = assertValid("{ name \"Max\" }")
        assertEquals(1, count(node, AsnTypes.NAMED_VALUE))
        assertEquals(0, count(node, AsnTypes.COMMA))
    }

    /**
     * Use case: an empty named value list.
     * Expected: no error, no `namedValue`.
     */
    fun testEmptyList() {
        val node = assertValid("{ }")
        assertEquals(0, count(node, AsnTypes.NAMED_VALUE))
    }

    /**
     * Use case: a named value whose own value is itself a nested named value list, recursing back into
     * `valueNotation`.
     * Expected: both levels parse as their own `namedValueList`, no error.
     */
    fun testNestedNamedValueList() {
        val node = assertValid("{ address { street \"Main St\", zip \"12345\" } }")
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE_LIST))
    }

    /**
     * Use case: a named value whose own value is a `choiceValue`, recursing back into `valueNotation`.
     * Expected: no error, the nested `choiceValue` is found.
     */
    fun testNestedChoiceValue() {
        val node = assertValid("{ contact telephone: \"0123456789\" }")
        assertEquals(1, count(node, AsnTypes.CHOICE_VALUE))
    }

    /**
     * Use case: every prefix of a complete named value list, typed character by character.
     * Expected: no exception, the tree covers exactly that prefix.
     */
    fun testEveryPrefixParsesWithoutException() {
        val text = "{ name \"Max\", age 42 }"
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val node = parseValue(prefix)
            assertEquals(prefix, node.text)
        }
    }

    /**
     * Use case: an empty input, a comment only, and an opening brace only.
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
        val text = "{ name \"Max\" /* open"
        val node = parseValue(text)
        assertEquals(text, node.text)
    }

    /**
     * Use case: the comma between two named values is missing.
     * Expected: exactly one error (the missing separator), both named values still parse, the whole text is
     * covered - the missing comma must not desync the rest of the list into unrelated junk.
     */
    fun testMissingCommaBetweenNamedValues() {
        val text = "{ name \"Max\" age 42 }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: a superfluous comma directly in front of the closing brace.
     * Expected: exactly one error (the trailing separator), both named values still parse, the whole text is
     * covered.
     */
    fun testTrailingCommaBeforeClosingBrace() {
        val text = "{ name \"Max\", age 42, }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: several commas in a row between two named values.
     * Expected: one error per superfluous comma beyond the first, both named values still parse, the whole
     * text is covered.
     */
    fun testMultipleCommasInARowBetweenNamedValues() {
        val text = "{ name \"Max\", , , age 42 }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE))
        assertEquals(2, errors(node))
    }

    /**
     * Use case: several commas in a row directly in front of the closing brace.
     * Expected: one error per trailing comma, both named values still parse, the whole text is covered.
     */
    fun testMultipleTrailingCommasBeforeClosingBrace() {
        val text = "{ name \"Max\", age 42, , , }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.NAMED_VALUE))
        assertEquals(3, errors(node))
    }
}
