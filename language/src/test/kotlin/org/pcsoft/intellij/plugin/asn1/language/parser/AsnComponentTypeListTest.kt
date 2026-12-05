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
 * Tests for the component type list as a rule of its own (`componentTypeList`, X.680 clauses 25, 26, 29), parsed
 * without any module around it.
 */
class AsnComponentTypeListTest : BasePlatformTestCase() {
    private fun parseValue(text: String): ASTNode {
        val definition = AsnParserDefinition()
        val builder = PsiBuilderFactory.getInstance().createBuilder(definition, definition.createLexer(project), text)
        return AsnParser().parse(AsnTypes.COMPONENT_TYPE_LIST, builder)
    }

    private fun count(node: ASTNode, type: IElementType): Int =
        (if (node.elementType == type) 1 else 0) + node.getChildren(null).sumOf { count(it, type) }

    private fun errors(node: ASTNode): Int = count(node, TokenType.ERROR_ELEMENT)

    private fun assertValid(text: String): ASTNode {
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals("Unexpected error in: $text", 0, errors(node))
        // At least the root componentTypeList itself; a nested structured component adds more of its own
        // (see testNestedStructuredComponents), so this is a baseline sanity check, not an exact count.
        assertTrue(count(node, AsnTypes.COMPONENT_TYPE_LIST) >= 1)
        return node
    }

    /**
     * Use case: a component list with a mandatory component for every builtin value type.
     * Expected: one `componentType` per entry, no error.
     */
    fun testMandatoryComponents() {
        val node = assertValid("{ name UTF8String, age INTEGER }")
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
    }

    /**
     * Use case: a component list with a single entry.
     * Expected: one `componentType`, no comma, no error.
     */
    fun testSingleEntry() {
        val node = assertValid("{ name UTF8String }")
        assertEquals(1, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(0, count(node, AsnTypes.COMMA))
    }

    /**
     * Use case: an empty component list, valid for SEQUENCE/SET (checked by the annotator, not the parser).
     * Expected: no error, no `componentType`.
     */
    fun testEmptyList() {
        val node = assertValid("{ }")
        assertEquals(0, count(node, AsnTypes.COMPONENT_TYPE))
    }

    /**
     * Use case: a component marked `OPTIONAL`, and one with a `DEFAULT` value.
     * Expected: both parse structurally as `componentOptionality`, no error.
     */
    fun testOptionalAndDefaultComponents() {
        val node = assertValid("{ name UTF8String OPTIONAL, age INTEGER DEFAULT 42 }")
        assertEquals(2, count(node, AsnTypes.COMPONENT_OPTIONALITY))
    }

    /**
     * Use case: a component whose own type is a nested SEQUENCE, SET and CHOICE, each with its own components -
     * a component's type recurses back into `typeNotation`.
     * Expected: every nesting level parses as its own `componentTypeList`, no error.
     */
    fun testNestedStructuredComponents() {
        val node = assertValid("{ a CHOICE { b SEQUENCE { c SET { d INTEGER } } } }")
        assertEquals(4, count(node, AsnTypes.COMPONENT_TYPE_LIST))
    }

    /**
     * Use case: a component's `DEFAULT` without a value, directly followed by the comma that separates it from
     * the next component (X.680 clause 25.1 requires a value; the comma must not be swallowed as if it were one).
     * Expected: exactly one error (the missing value), and the second component still parses normally behind
     * the comma.
     */
    fun testIncompleteDefaultBeforeComma() {
        val text = "{ age INTEGER DEFAULT, name UTF8String }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: a component's `DEFAULT` without a value, directly followed by the closing brace of the
     * component list.
     * Expected: exactly one error (the missing value), and the list still closes cleanly at that brace.
     */
    fun testIncompleteDefaultBeforeClosingBrace() {
        val text = "{ age INTEGER DEFAULT }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(1, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: every prefix of a complete component list, typed character by character.
     * Expected: no exception, the tree covers exactly that prefix.
     */
    fun testEveryPrefixParsesWithoutException() {
        val text = "{ name UTF8String OPTIONAL, age INTEGER DEFAULT 42 }"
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
        val text = "{ name UTF8String /* open"
        val node = parseValue(text)
        assertEquals(text, node.text)
    }

    /**
     * Use case: the comma between two components is missing.
     * Expected: exactly one error (the missing separator), both components still parse, the whole text is
     * covered - the missing comma must not desync the rest of the list into unrelated junk.
     */
    fun testMissingCommaBetweenComponents() {
        val text = "{ name UTF8String age INTEGER }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: a superfluous comma directly in front of the closing brace.
     * Expected: exactly one error (the trailing separator), both components still parse, the whole text is
     * covered.
     */
    fun testTrailingCommaBeforeClosingBrace() {
        val text = "{ name UTF8String, age INTEGER, }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(1, errors(node))
    }

    /**
     * Use case: several commas in a row between two components.
     * Expected: one error per superfluous comma beyond the first, both components still parse, the whole
     * text is covered.
     */
    fun testMultipleCommasInARowBetweenComponents() {
        val text = "{ name UTF8String, , , age INTEGER }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(2, errors(node))
    }

    /**
     * Use case: several commas in a row directly in front of the closing brace.
     * Expected: one error per trailing comma, both components still parse, the whole text is covered.
     */
    fun testMultipleTrailingCommasBeforeClosingBrace() {
        val text = "{ name UTF8String, age INTEGER, , , }"
        val node = parseValue(text)
        assertEquals(text, node.text)
        assertEquals(2, count(node, AsnTypes.COMPONENT_TYPE))
        assertEquals(3, errors(node))
    }
}
