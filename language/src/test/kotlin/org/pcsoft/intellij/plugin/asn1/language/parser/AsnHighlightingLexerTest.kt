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

import com.intellij.lexer.Lexer
import com.intellij.psi.TokenType
import com.intellij.psi.search.PsiTodoSearchHelper
import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnHighlightingLexer], which tells documentation comments apart from block comments.
 */
class AsnHighlightingLexerTest : BasePlatformTestCase() {
    private fun lex(text: String, lexer: Lexer = AsnHighlightingLexer()): List<Pair<IElementType, String>> {
        lexer.start(text)
        val tokens = mutableListOf<Pair<IElementType, String>>()
        while (true) {
            val type = lexer.tokenType ?: break
            if (type != TokenType.WHITE_SPACE) {
                tokens += type to text.substring(lexer.tokenStart, lexer.tokenEnd)
            }
            lexer.advance()
        }
        return tokens
    }

    private fun assertSingleToken(type: IElementType, text: String) = assertEquals(listOf(type to text), lex(text))

    /**
     * Use case: a comment opened the JavaDoc way, in one line, over several lines, empty, and with a nested comment.
     * Expected: each is one documentation comment.
     */
    fun testDocumentationComments() {
        listOf(
            "/** a */",
            "/**\n * @field a: text\n */",
            "/***/",
            "/** a /* nested */ b */",
        ).forEach { assertSingleToken(AsnHighlightingLexer.DOC_COMMENT, it) }
    }

    /**
     * Use case: a documentation comment is being typed and not closed yet.
     * Expected: it is a documentation comment as soon as the second asterisk is typed.
     */
    fun testUnterminatedDocumentationComment() {
        assertSingleToken(AsnHighlightingLexer.DOC_COMMENT, "/**")
        assertSingleToken(AsnHighlightingLexer.DOC_COMMENT, "/** a INTEGER ::= 1")
    }

    /**
     * Use case: ordinary block comments, among them the empty one, which has two asterisks but documents nothing,
     * and one which only contains a documentation comment.
     * Expected: they stay block comments.
     */
    fun testOrdinaryBlockComments() {
        listOf("/**/", "/*", "/* a */", "/* /** a */ */").forEach {
            assertSingleToken(AsnTypes.BLOCK_COMMENT, it)
        }
    }

    /**
     * Use case: the opening of a documentation comment stands inside a line comment or a string.
     * Expected: no documentation comment is reported.
     */
    fun testNoDocumentationCommentInsideOtherTokens() {
        assertSingleToken(AsnTypes.LINE_COMMENT, "-- /** a */")
        assertFalse(lex("\"/** a */\"").any { it.first == AsnHighlightingLexer.DOC_COMMENT })
    }

    /**
     * Use case: a documentation comment between other tokens.
     * Expected: apart from the type of that comment, the tokens are exactly those of the parser's lexer.
     */
    fun testOtherTokensAreThoseOfTheParserLexer() {
        val text = "a INTEGER /** doc */ ::= 1 /* block */ -- line"
        val expected = lex(text, AsnLexerAdapter()).map { (type, value) ->
            (if (value == "/** doc */") AsnHighlightingLexer.DOC_COMMENT else type) to value
        }
        assertEquals(expected, lex(text))
    }

    /**
     * Use case: a TODO item is written into a documentation comment.
     * Expected: the platform still finds it, the documentation comment counts as a comment.
     */
    fun testTodoInDocumentationCommentIsFound() {
        val file = myFixture.configureByText(AsnFileType, "/** TODO document this */\nA DEFINITIONS ::= BEGIN END")
        assertEquals(1, PsiTodoSearchHelper.getInstance(project).findTodoItems(file).size)
    }
}
