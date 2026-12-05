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
 * Tests for the CHOICE value as a rule of its own (`choiceValue`, X.680 clause 29.6), parsed directly as its own
 * root, without the `choiceValueGuard` disambiguation `valueNotation` otherwise applies - see
 * [AsnValueAssignmentParserTest] for that.
 */
class AsnChoiceValueTest : BasePlatformTestCase() {
    private fun parseValue(text: String): ASTNode {
        val definition = AsnParserDefinition()
        val builder = PsiBuilderFactory.getInstance().createBuilder(definition, definition.createLexer(project), text)
        return AsnParser().parse(AsnTypes.CHOICE_VALUE, builder)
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
     * Use case: a chosen alternative with a string value.
     * Expected: one `choiceValueRef`, no error.
     */
    fun testChosenAlternative() {
        val node = assertValid("telephone: \"0123456789\"")
        assertEquals(1, count(node, AsnTypes.CHOICE_VALUE_REF))
    }

    /**
     * Use case: a chosen alternative whose own value is itself a nested named value list, recursing back into
     * `valueNotation`.
     * Expected: no error, the nested `namedValueList` is found.
     */
    fun testNestedNamedValueList() {
        val node = assertValid("address: { street \"Main St\", zip \"12345\" }")
        assertEquals(1, count(node, AsnTypes.NAMED_VALUE_LIST))
    }

    /**
     * Use case: a missing value behind the colon.
     * Expected: an error is reported, the already typed name and colon stay in the tree.
     */
    fun testMissingValueIsReported() {
        val node = parseValue("telephone:")
        assertEquals("telephone:", node.text)
        assertTrue(errors(node) > 0)
    }

    /**
     * Use case: every prefix of a complete choice value, typed character by character.
     * Expected: no exception, the tree covers exactly that prefix.
     */
    fun testEveryPrefixParsesWithoutException() {
        val text = "telephone: \"0123456789\""
        for (length in 0..text.length) {
            val prefix = text.substring(0, length)
            val node = parseValue(prefix)
            assertEquals(prefix, node.text)
        }
    }

    /**
     * Use case: an empty input, a comment only, and a name without a colon.
     * Expected: no exception, the tree covers the whole text.
     */
    fun testEmptyAndIncompleteInput() {
        for (text in listOf("", "-- only a comment", "telephone")) {
            val node = parseValue(text)
            assertEquals(text, node.text)
        }
    }
}
