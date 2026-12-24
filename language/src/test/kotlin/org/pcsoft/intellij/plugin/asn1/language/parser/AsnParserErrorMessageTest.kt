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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests that syntax errors name tokens and constructs the way the user knows them.
 */
class AsnParserErrorMessageTest : BasePlatformTestCase() {
    private fun messages(text: String): List<String> {
        val file = myFixture.configureByText("test.asn", text)
        // The part behind ", got" repeats what the user has written.
        return PsiTreeUtil.findChildrenOfType(file, PsiErrorElement::class.java)
            .map { it.errorDescription.substringBefore(", got ") }
    }

    private fun firstMessage(body: String): String? = messages("M DEFINITIONS ::= BEGIN $body END").firstOrNull()

    /**
     * Use case: the token types as they appear inside an "expected" message.
     * Expected: keywords and symbols as written, other tokens described, no internal name.
     */
    fun testTokenNames() {
        assertEquals("OF", AsnTypes.OF_KEYWORD.toString())
        assertEquals("::=", AsnTypes.ASSIGN.toString())
        assertEquals("\"", AsnTypes.STRING_END.toString())
        assertEquals("\"\"", AsnTypes.STRING_ESCAPE.toString())
        assertEquals("number", AsnTypes.NUMBER.toString())
        assertEquals("real number", AsnTypes.REAL_NUMBER.toString())
        assertEquals("identifier", AsnTypes.IDENTIFIER.toString())
        assertEquals("upper-case name", AsnTypes.UPPER_REFERENCE.toString())
        assertEquals("text", AsnTypes.STRING_TEXT.toString())
        assertEquals("quote", AsnTypes.BINARY_END.toString())
        assertEquals("digits", AsnTypes.BINARY_TEXT.toString())
        assertEquals("symbol", AsnTypes.OTHER_SYMBOL.toString())
        assertEquals("comment", AsnTypes.LINE_COMMENT.toString())
        assertEquals("character", AsnTypes.BAD_CHARACTER.toString())
    }

    /**
     * Use case: a single thing is missing.
     * Expected: the message names exactly that thing.
     */
    fun testMessagesNameTheMissingPart() {
        val cases = listOf(
            "x INTEGER (MIN<..< | 20) ::= 1" to "<upper bound> expected",
            "x CHOICE { a , b INTEGER } ::= b: 1" to "<type> expected",
            "x SEQUENCE SIZE (1) n INTEGER ::= { }" to "OF expected",
            "x OCTET STRING (ENCODED { 1 2 }) ::= ''H" to "BY expected",
            "x INTEGER (ALL 5) ::= 1" to "EXCEPT expected",
            "x SEQUENCE OF INTEGER (WITH (1)) ::= { }" to "COMPONENT or COMPONENTS expected",
            "x BIT STRING { f() } ::= { }" to "<number or value reference> expected",
            "x ENUMERATED { , on } ::= on" to "This ',' is superfluous",
        )
        for ((body, expected) in cases) {
            assertEquals(body, expected, firstMessage(body))
        }
        assertEquals(listOf("DEFINITIONS expected"), messages("M"))
    }

    /**
     * Use case: the `::=` of a value assignment is not typed yet, in front of `END` and of the next assignment.
     * Expected: only "'::=' expected", and the next assignment is parsed on its own.
     */
    fun testMissingAssignmentSignIsOneShortError() {
        val expected = listOf("'::=' expected")
        for (body in listOf(
            "x INTEGER", "x OBJECT IDENTIFIER", "x INTEGER (0..9)", "x SEQUENCE { a INTEGER }",
            "x SEQUENCE SIZE (1) OF INTEGER", "x INTEGER y BOOLEAN ::= TRUE", "x INTEGER 5",
        )) {
            assertEquals(body, expected, messages("M DEFINITIONS ::= BEGIN $body END").take(1))
        }
        assertEquals(expected, messages("M DEFINITIONS ::= BEGIN x INTEGER (0..9) y BOOLEAN ::= TRUE END"))
        val assignments = PsiTreeUtil.collectElements(myFixture.file) {
            it.node?.elementType == AsnTypes.VALUE_ASSIGNMENT
        }
        assertEquals(2, assignments.size)
    }

    /**
     * Use case: an excluded or missing bound of a value range, with and without "<".
     * Expected: no message names the optional "<".
     */
    fun testOptionalBoundMarkIsNeverNamed() {
        assertEquals("<upper bound> expected", firstMessage("x INTEGER (1..) ::= 1"))
        assertEquals("<upper bound> expected", firstMessage("x INTEGER (1..<) ::= 1"))
        assertEquals("<upper bound> expected", firstMessage("x INTEGER (MIN<..) ::= 1"))
    }

    /**
     * Use case: the module is not closed.
     * Expected: the message does not enumerate every token that could stand in a module body.
     */
    fun testMissingEndIsShort() {
        assertEquals(listOf("END, identifier or upper-case name expected"), messages("M DEFINITIONS ::= BEGIN"))
    }

    /**
     * Use case: constraint examples and module headers are broken in every way: cut off after each character, each
     * token removed and a superfluous token inserted in front of each token.
     * Expected: no message contains an internal name of a token or grammar rule or the optional "<", no message is
     * quoted twice, and none enumerates more than [MAX_ALTERNATIVES] alternatives.
     */
    fun testNoMessageIsInternalOrOverlong() {
        val offending = sortedSetOf<String>()
        for (input in brokenInputs()) {
            for (message in messages(input)) {
                val alternatives = message.removeSuffix(" expected").split(", ", " or ")
                if (INTERNAL_NAME.containsMatchIn(message) || "''" in message || "<" in alternatives ||
                    alternatives.size > MAX_ALTERNATIVES
                ) {
                    offending += message
                }
            }
        }

        assertEquals(emptyList<String>(), offending.toList())
    }

    private fun brokenInputs(): Sequence<String> = sequence {
        for (example in EXAMPLES) {
            val text = "M { iso(1) 2 } DEFINITIONS AUTOMATIC TAGS EXTENSIBILITY IMPLIED ::= BEGIN $example END"
            for (length in 0..text.length) yield(text.substring(0, length))
            val lexer = AsnLexerAdapter()
            lexer.start(text)
            while (lexer.tokenType != null) {
                if (lexer.tokenType != TokenType.WHITE_SPACE) {
                    yield(text.removeRange(lexer.tokenStart, lexer.tokenEnd))
                    for (extra in listOf("(", ")", "{", "}", ",", "::=", "x", "1", "|", "..")) {
                        yield(text.substring(0, lexer.tokenStart) + extra + " " + text.substring(lexer.tokenStart))
                    }
                }
                lexer.advance()
            }
        }
    }

    private companion object {
        const val MAX_ALTERNATIVES = 9

        // Type names and constant names of tokens, and words that only name grammar rules.
        val INTERNAL_NAME = Regex(
            "AsnTokenType|[A-Z]+_[A-Z]+|<[^>]*(spec|notation|endpoint|intersection|obj id|elements)[^>]*>",
        )

        val EXAMPLES = listOf(
            "t INTEGER ::= 9 x INTEGER (MIN<..<t | 20, ..., 40 ! INTEGER : 3) (ALL EXCEPT 5) ::= 20",
            "s IA5String (SIZE (1..4) ^ FROM (\"a\"..\"z\" | \"_\") EXCEPT PATTERN \"a#(2,3)\") ::= \"ab\"",
            "p SEQUENCE SIZE (1) OF n INTEGER (0..9 INTERSECTION (INCLUDES INTEGER (1))) ::= { n 1 }",
            "r SEQUENCE { a INTEGER (0..9) DEFAULT 1, b UTF8String OPTIONAL } " +
                    "(WITH COMPONENTS { ..., a (1), b PRESENT }) ::= { a 1 }",
            "c CHOICE { l INTEGER, m BIT STRING { f(0) } } (WITH COMPONENT (1)) ::= m: { f }",
            "o OCTET STRING (CONTAINING INTEGER ENCODED BY { iso(1) 2 }) (CONSTRAINED BY { { x } }) ::= 'FF'H",
            "d TIME (SETTINGS \"Basic=Date\") ::= \"2026\"",
            "e ENUMERATED { on(1), off } ::= on",
        )
    }
}
