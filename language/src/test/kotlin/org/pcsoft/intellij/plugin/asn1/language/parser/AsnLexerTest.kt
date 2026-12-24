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

import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the ASN.1 lexer ([AsnLexerAdapter] on top of the generated lexer).
 */
class AsnLexerTest : BasePlatformTestCase() {
    private fun lex(text: String): List<Pair<IElementType, String>> {
        val lexer = AsnLexerAdapter()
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

    private fun types(text: String): List<IElementType> = lex(text).map { it.first }

    /**
     * Use case: a module header is typed with all of its keywords.
     * Expected: every keyword gets its own token type, `::=` is the assignment token.
     */
    fun testKeywords() {
        assertEquals(
            listOf(
                AsnTypes.DEFINITIONS, AsnTypes.BEGIN, AsnTypes.END, AsnTypes.EXPLICIT, AsnTypes.IMPLICIT,
                AsnTypes.AUTOMATIC, AsnTypes.TAGS, AsnTypes.EXTENSIBILITY, AsnTypes.IMPLIED,
                AsnTypes.INSTRUCTIONS, AsnTypes.ASSIGN,
            ),
            types("DEFINITIONS BEGIN END EXPLICIT IMPLICIT AUTOMATIC TAGS EXTENSIBILITY IMPLIED INSTRUCTIONS ::="),
        )
    }

    /**
     * Use case: an object identifier is typed.
     * Expected: braces, parentheses, numbers and names are separate tokens, upper case names are references,
     * lower case names are identifiers.
     */
    fun testObjectIdentifierTokens() {
        assertEquals(
            listOf(
                AsnTypes.LBRACE, AsnTypes.IDENTIFIER, AsnTypes.LPAREN, AsnTypes.NUMBER, AsnTypes.RPAREN,
                AsnTypes.IDENTIFIER, AsnTypes.NUMBER, AsnTypes.RBRACE, AsnTypes.UPPER_REFERENCE,
            ),
            types("{ iso(1) identified-organization 3 } Module"),
        )
    }

    /**
     * Use case: names with hyphens (`Foo-Bar`) and a name followed directly by a comment (`Foo--c`).
     * Expected: single hyphens belong to the name, a double hyphen starts a comment.
     */
    fun testHyphenRules() {
        assertEquals(listOf(AsnTypes.UPPER_REFERENCE to "Foo-Bar"), lex("Foo-Bar"))
        assertEquals(
            listOf(AsnTypes.UPPER_REFERENCE to "Foo", AsnTypes.LINE_COMMENT to "--c"),
            lex("Foo--c"),
        )
        assertEquals(
            listOf(AsnTypes.UPPER_REFERENCE to "Foo", AsnTypes.MINUS to "-"),
            lex("Foo-"),
        )
    }

    /**
     * Use case: a line comment ends at the end of the line or at the next double hyphen.
     * Expected: the text behind the closing `--` is lexed as regular tokens again.
     */
    fun testLineComments() {
        assertEquals(listOf(AsnTypes.LINE_COMMENT to "-- text"), lex("-- text"))
        assertEquals(
            listOf(AsnTypes.LINE_COMMENT to "-- a - b --", AsnTypes.NUMBER to "1"),
            lex("-- a - b -- 1"),
        )
        assertEquals(
            listOf(AsnTypes.LINE_COMMENT to "-- text", AsnTypes.NUMBER to "2"),
            lex("-- text\n2"),
        )
    }

    /**
     * Use case: block comments, also nested ones.
     * Expected: the whole comment, with all nesting levels, is exactly one token.
     */
    fun testBlockComments() {
        assertEquals(listOf(AsnTypes.BLOCK_COMMENT to "/* a */"), lex("/* a */"))
        assertEquals(
            listOf(AsnTypes.BLOCK_COMMENT to "/* a /* b */ c */", AsnTypes.NUMBER to "1"),
            lex("/* a /* b */ c */ 1"),
        )
    }

    /**
     * Use case: the user has typed the opening delimiter of a block comment but not yet the end of the comment (also nested and unbalanced).
     * Expected: the comment runs to the end of the input, the lexer does not fail.
     */
    fun testUnterminatedBlockComment() {
        assertEquals(listOf(AsnTypes.BLOCK_COMMENT to "/* open"), lex("/* open"))
        assertEquals(listOf(AsnTypes.BLOCK_COMMENT to "/* a /* b */ c"), lex("/* a /* b */ c"))
        assertEquals(listOf(AsnTypes.BLOCK_COMMENT to "/*"), lex("/*"))
        assertEquals(listOf(AsnTypes.BLOCK_COMMENT to "/*/"), lex("/*/"))
    }

    /**
     * Use case: incomplete or foreign characters are typed.
     * Expected: `::` and non-ASCII characters are bad characters, ASCII punctuation without its own token type is an
     * ordinary symbol, nothing makes the lexer fail.
     */
    fun testBadAndOtherCharacters() {
        assertEquals(listOf(AsnTypes.BAD_CHARACTER to "::"), lex("::"))
        assertEquals(listOf(AsnTypes.BAD_CHARACTER to "§"), lex("§"))
        assertEquals(
            listOf(AsnTypes.OTHER_SYMBOL to ";", AsnTypes.OTHER_SYMBOL to "\\"),
            lex("; \\"),
        )
    }

    /**
     * Use case: a tagged type with each tag class, a negative number and a mode is typed.
     * Expected: the brackets and the class keywords get their own token types; a bracket is no ordinary symbol any
     * more, also without a space next to it.
     */
    fun testTagTokens() {
        assertEquals(
            listOf(
                AsnTypes.LBRACKET, AsnTypes.APPLICATION_KEYWORD, AsnTypes.NUMBER, AsnTypes.RBRACKET, AsnTypes.IMPLICIT,
                AsnTypes.LBRACKET, AsnTypes.PRIVATE_KEYWORD, AsnTypes.MINUS, AsnTypes.NUMBER, AsnTypes.RBRACKET,
                AsnTypes.LBRACKET, AsnTypes.UNIVERSAL_KEYWORD, AsnTypes.IDENTIFIER, AsnTypes.RBRACKET, AsnTypes.UPPER_REFERENCE,
            ),
            types("[APPLICATION 5] IMPLICIT [PRIVATE -1][UNIVERSAL n]INTEGER"),
        )
        assertEquals(listOf(AsnTypes.LBRACKET, AsnTypes.LBRACKET, AsnTypes.RBRACKET), types("[[]"))
    }

    /**
     * Use case: names that only start like a tag class, and the class keywords in lower case.
     * Expected: they are ordinary references and identifiers, not keywords.
     */
    fun testTagClassKeywordsAreWholeWords() {
        assertEquals(
            listOf(AsnTypes.UPPER_REFERENCE, AsnTypes.UPPER_REFERENCE, AsnTypes.IDENTIFIER),
            types("APPLICATIONS UNIVERSAL-Type private"),
        )
    }

    /**
     * Use case: the keywords of constraints and the special real values.
     * Expected: each gets its own token type, a longer name starting with a keyword stays a reference.
     */
    fun testConstraintKeywords() {
        assertEquals(
            listOf(
                AsnTypes.SIZE_KEYWORD, AsnTypes.FROM_KEYWORD, AsnTypes.PATTERN_KEYWORD, AsnTypes.SETTINGS_KEYWORD,
                AsnTypes.INCLUDES_KEYWORD, AsnTypes.WITH_KEYWORD, AsnTypes.COMPONENT_KEYWORD,
                AsnTypes.COMPONENTS_KEYWORD, AsnTypes.PRESENT_KEYWORD, AsnTypes.ABSENT_KEYWORD,
                AsnTypes.MIN_KEYWORD, AsnTypes.MAX_KEYWORD, AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD,
                AsnTypes.EXCEPT_KEYWORD, AsnTypes.ALL_KEYWORD, AsnTypes.CONTAINING_KEYWORD, AsnTypes.ENCODED_KEYWORD,
                AsnTypes.BY_KEYWORD, AsnTypes.CONSTRAINED_KEYWORD,
            ),
            types(
                "SIZE FROM PATTERN SETTINGS INCLUDES WITH COMPONENT COMPONENTS PRESENT ABSENT MIN MAX UNION " +
                        "INTERSECTION EXCEPT ALL CONTAINING ENCODED BY CONSTRAINED",
            ),
        )
        assertEquals(
            listOf(AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY, AsnTypes.NOT_A_NUMBER),
            types("PLUS-INFINITY MINUS-INFINITY NOT-A-NUMBER"),
        )
        assertEquals(listOf(AsnTypes.UPPER_REFERENCE, AsnTypes.UPPER_REFERENCE), types("SIZES MAX-VALUE"))
    }

    /**
     * Use case: the operators of constraints, also directly next to numbers.
     * Expected: the longest operator wins, and `1..2` is not read as a real number.
     */
    fun testConstraintOperators() {
        assertEquals(
            listOf(
                AsnTypes.ELLIPSIS, AsnTypes.RANGE, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.LESS, AsnTypes.EXCLAMATION,
            ),
            types("... .. | ^ < !"),
        )
        assertEquals(listOf(AsnTypes.NUMBER, AsnTypes.RANGE, AsnTypes.NUMBER), types("1..2"))
    }

    /**
     * Use case: the "." of an ObjectClassFieldType (X.681 clause 14) and the "@" of a table constraint's relational
     * reference (X.682 clause 12.1) are typed, also directly next to a word.
     * Expected: each gets its own token type, distinct from the other ASCII punctuation (`OTHER_SYMBOL`); a real
     * number still wins over a lone `.`.
     */
    fun testObjectClassFieldTokens() {
        assertEquals(listOf(AsnTypes.DOT to ".", AsnTypes.AT_SIGN to "@"), lex(". @"))
        assertEquals(
            listOf(AsnTypes.UPPER_REFERENCE to "A", AsnTypes.DOT to ".", AsnTypes.AMPERSAND to "&", AsnTypes.UPPER_REFERENCE to "B"),
            lex("A.&B"),
        )
        assertEquals(listOf(AsnTypes.REAL_NUMBER to "1.5"), lex("1.5"))
    }

    /**
     * Use case: the comma separating the entries of a list, e.g. a named bit list.
     * Expected: the comma gets its own token type, distinct from the other ASCII punctuation (`OTHER_SYMBOL`).
     */
    fun testComma() {
        assertEquals(listOf(AsnTypes.COMMA to ","), lex(","))
        assertEquals(
            listOf(AsnTypes.IDENTIFIER to "a", AsnTypes.COMMA to ",", AsnTypes.IDENTIFIER to "b"),
            lex("a,b"),
        )
    }

    /**
     * Use case: the colon separating a `CHOICE` value's chosen alternative from its value.
     * Expected: the colon gets its own token type, distinct from the other ASCII punctuation (`OTHER_SYMBOL`)
     * and from `::=`/`::`, which still take priority as the longer match.
     */
    fun testColon() {
        assertEquals(listOf(AsnTypes.COLON to ":"), lex(":"))
        assertEquals(
            listOf(AsnTypes.IDENTIFIER to "a", AsnTypes.COLON to ":", AsnTypes.IDENTIFIER to "b"),
            lex("a:b"),
        )
        assertEquals(listOf(AsnTypes.ASSIGN to "::="), lex("::="))
        assertEquals(listOf(AsnTypes.BAD_CHARACTER to "::"), lex("::"))
    }

    /**
     * Use case: numbers with leading zeros are typed.
     * Expected: the lexer still produces one number token; the annotator reports the problem.
     */
    fun testNumbers() {
        assertEquals(listOf(AsnTypes.NUMBER to "0", AsnTypes.NUMBER to "123", AsnTypes.NUMBER to "007"), lex("0 123 007"))
    }

    /**
     * Use case: a string with plain text, an escaped quote (`""`) and an empty string.
     * Expected: the opening/closing quote, the text and the escape are separate token types.
     */
    fun testStrings() {
        assertEquals(
            listOf(AsnTypes.STRING_START to "\"", AsnTypes.STRING_TEXT to "Hello", AsnTypes.STRING_END to "\""),
            lex("\"Hello\""),
        )
        assertEquals(
            listOf(
                AsnTypes.STRING_START to "\"", AsnTypes.STRING_TEXT to "a", AsnTypes.STRING_ESCAPE to "\"\"",
                AsnTypes.STRING_TEXT to "b", AsnTypes.STRING_END to "\"",
            ),
            lex("\"a\"\"b\""),
        )
        assertEquals(
            listOf(AsnTypes.STRING_START to "\"", AsnTypes.STRING_END to "\""),
            lex("\"\""),
        )
    }

    /**
     * Use case: a string whose closing quote is missing.
     * Expected: the text runs to the end of the input as a `STRING_TEXT` token, no `STRING_END`, no exception.
     */
    fun testUnterminatedString() {
        assertEquals(
            listOf(AsnTypes.STRING_START to "\"", AsnTypes.STRING_TEXT to "open"),
            lex("\"open"),
        )
    }

    /**
     * Use case: a bit string and an octet string literal, complete and while still being typed (no "B"/"H" yet).
     * Expected: the opening quote and the content are highlighted as soon as they are typed, the closing quote
     * only carries its suffix once typed.
     */
    fun testBinaryStrings() {
        assertEquals(
            listOf(AsnTypes.BINARY_START to "'", AsnTypes.BINARY_TEXT to "101", AsnTypes.BINARY_END to "'B"),
            lex("'101'B"),
        )
        assertEquals(
            listOf(AsnTypes.BINARY_START to "'", AsnTypes.BINARY_TEXT to "A0", AsnTypes.BINARY_END to "'H"),
            lex("'A0'H"),
        )
        assertEquals(
            listOf(AsnTypes.BINARY_START to "'", AsnTypes.BINARY_TEXT to "101"),
            lex("'101"),
        )
    }

    /**
     * Use case: the editor restarts the lexer at an arbitrary token boundary for incremental highlighting.
     * Expected: the lexer is in the initial state at every token boundary, also after a block comment.
     */
    fun testLexerIsStatelessBetweenTokens() {
        val lexer = AsnLexerAdapter()
        lexer.start("A /* x /* y */ z */ B {")
        while (lexer.tokenType != null) {
            assertEquals(0, lexer.state)
            lexer.advance()
        }
    }

    /**
     * Use case: empty input.
     * Expected: no token at all.
     */
    fun testEmptyInput() {
        assertTrue(lex("").isEmpty())
    }
}
