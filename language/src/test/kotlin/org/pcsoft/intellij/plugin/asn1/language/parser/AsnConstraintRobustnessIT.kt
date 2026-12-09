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

import com.intellij.psi.PsiErrorElement
import com.intellij.psi.TokenType
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Integration tests running the whole highlighting (parser, all annotators, value and constraint evaluation) over
 * broken versions of constraint examples, as they appear while the user is typing. Any exception or logged error of
 * the platform fails the test.
 */
class AsnConstraintRobustnessIT : BasePlatformTestCase() {
    private fun module(body: String) = "M DEFINITIONS ::= BEGIN $body END"

    private fun highlight(text: String) {
        myFixture.configureByText("test.asn", text)
        myFixture.doHighlighting()
    }

    private fun tokensOf(text: String): List<IntRange> {
        val lexer = AsnLexerAdapter()
        lexer.start(text)
        val tokens = mutableListOf<IntRange>()
        while (lexer.tokenType != null) {
            if (lexer.tokenType != TokenType.WHITE_SPACE) tokens += lexer.tokenStart until lexer.tokenEnd
            lexer.advance()
        }
        return tokens
    }

    /**
     * Use case: the examples used by the tests below are typed completely.
     * Expected: none of them has a parser error, so the broken versions start from valid text.
     */
    fun testExamplesAreSyntacticallyValid() {
        for (example in EXAMPLES) {
            highlight(module(example))
            val errors = PsiTreeUtil.findChildrenOfType(myFixture.file, PsiErrorElement::class.java)
                .map { it.errorDescription }
            assertEquals(example, emptyList<String>(), errors)
        }
    }

    /**
     * Use case: every example is typed character by character at the end of a module.
     * Expected: highlighting every intermediate state works without exception.
     */
    fun testHighlightingEveryPrefix() {
        for (example in EXAMPLES) {
            val text = module(example)
            for (length in text.indexOf(example)..text.length) {
                highlight(text.substring(0, length))
            }
        }
    }

    /**
     * Use case: an example is edited in its middle while the module stays closed: the text behind the caret remains.
     * Expected: highlighting works without exception when the example is cut off in front of `END`.
     */
    fun testHighlightingEveryPrefixInsideClosedModule() {
        for (example in EXAMPLES) {
            for (length in 0..example.length) {
                highlight(module(example.substring(0, length) + " next INTEGER ::= 1"))
            }
        }
    }

    /**
     * Use case: one token of an example is missing, e.g. a parenthesis, a keyword or a bound of a range.
     * Expected: highlighting works without exception for every such text.
     */
    fun testHighlightingWithEveryTokenMissing() {
        for (example in EXAMPLES) {
            for (token in tokensOf(example)) {
                highlight(module(example.removeRange(token)))
            }
        }
    }

    /**
     * Use case: a superfluous parenthesis, brace or separator is typed at any place of an example.
     * Expected: highlighting works without exception for every such text.
     */
    fun testHighlightingWithSuperfluousDelimiter() {
        for (example in EXAMPLES) {
            for (token in tokensOf(example)) {
                for (delimiter in listOf("(", ")", "{", "}", ",")) {
                    highlight(module(example.substring(0, token.first) + delimiter + example.substring(token.first)))
                }
            }
        }
    }

    private companion object {
        val EXAMPLES = listOf(
            "t INTEGER ::= 9 x INTEGER (MIN<..<t | 20, ..., 40 ! INTEGER : 3) (ALL EXCEPT 5) ::= 20",
            "s IA5String (SIZE (1..4) ^ FROM (\"a\"..\"z\" | \"_\") EXCEPT PATTERN \"a#(2,3)\") ::= \"ab\"",
            "p SEQUENCE SIZE (1) OF n INTEGER (0..9 INTERSECTION (INCLUDES INTEGER (1))) ::= { n 1 }",
            "r SEQUENCE { a INTEGER (0..9) DEFAULT 1, b UTF8String OPTIONAL } " +
                    "(WITH COMPONENTS { ..., a (1), b PRESENT }) ::= { a 1, b \"x\" }",
            "c CHOICE { l INTEGER, m BIT STRING { f(0) } (SIZE (8)) } (WITH COMPONENTS { l ABSENT, m }) ::= m: { f }",
            "e SET (WITH COMPONENT (on)) OF ENUMERATED { on, off } ::= { on }",
            "o OCTET STRING (CONTAINING INTEGER ENCODED BY { 1 2 }) (CONSTRAINED BY { { x } }) ::= 'FF'H",
            "d TIME (SETTINGS \"Basic=Date\" | \"2026\"..\"2027\") ::= \"2026\"",
            "a INTEGER (0..b) ::= b b INTEGER (0..a) ::= a",
            "q SEQUENCE ({ 1.5 } | { }) OF REAL ::= { PLUS-INFINITY, -1.5 }",
        )
    }
}
