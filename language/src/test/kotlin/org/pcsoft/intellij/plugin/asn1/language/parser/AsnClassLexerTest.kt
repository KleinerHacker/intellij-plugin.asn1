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

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for the tokens of information object classes (X.681): the keywords `CLASS`, `UNIQUE` and `SYNTAX`, the
 * ampersand of a field, and the colors of the keywords.
 */
class AsnClassLexerTest : BasePlatformTestCase() {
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
     * Use case: the keywords of a class assignment are typed, with `WITH` which exists for constraints already.
     * Expected: every one has its own keyword token, `WITH` stays the existing one.
     */
    fun testClassKeywords() {
        assertEquals(
            listOf(AsnTypes.CLASS_KEYWORD, AsnTypes.UNIQUE_KEYWORD, AsnTypes.WITH_KEYWORD, AsnTypes.SYNTAX_KEYWORD),
            types("CLASS UNIQUE WITH SYNTAX"),
        )
    }

    /**
     * Use case: a word that only starts with or contains a class keyword (`CLASSES`, `UNIQUELY`, `SYNTAX-OF`, `MY-CLASS`).
     * Expected: it is an ordinary upper case reference, the longest match wins.
     */
    fun testKeywordPrefixesAreReferences() {
        for (word in listOf("CLASSES", "UNIQUELY", "SYNTAX-OF", "MY-CLASS", "CLASS-X")) {
            assertEquals(word, listOf(AsnTypes.UPPER_REFERENCE to word), lex(word))
        }
    }

    /**
     * Use case: the keywords are written in lower or mixed case.
     * Expected: ASN.1 keywords are case sensitive, so they are plain identifiers or references.
     */
    fun testKeywordsAreCaseSensitive() {
        assertEquals(listOf(AsnTypes.IDENTIFIER, AsnTypes.IDENTIFIER), types("class unique"))
        assertEquals(listOf(AsnTypes.UPPER_REFERENCE), types("Class"))
    }

    /**
     * Use case: value fields and type fields, with the ampersand directly in front of the name and apart from it.
     * Expected: the ampersand is its own token, the name behind is an identifier (value field) or reference (type field).
     */
    fun testAmpersandAndFieldNames() {
        assertEquals(
            listOf(AsnTypes.AMPERSAND to "&", AsnTypes.IDENTIFIER to "code"),
            lex("&code"),
        )
        assertEquals(
            listOf(AsnTypes.AMPERSAND to "&", AsnTypes.UPPER_REFERENCE to "Argument"),
            lex("&Argument"),
        )
        assertEquals(listOf(AsnTypes.AMPERSAND, AsnTypes.IDENTIFIER), types("& code"))
        assertEquals(listOf(AsnTypes.AMPERSAND), types("&"))
        assertEquals(listOf(AsnTypes.AMPERSAND, AsnTypes.AMPERSAND), types("&&"))
    }

    /**
     * Use case: a whole class assignment is lexed.
     * Expected: every token has its type, nothing becomes a bad character or an ordinary symbol.
     */
    fun testWholeClass() {
        val tokens = types("OP ::= CLASS { &code INTEGER UNIQUE, &Arg OPTIONAL } WITH SYNTAX { CODE &code [ARG &Arg] }")
        assertFalse(tokens.contains(AsnTypes.BAD_CHARACTER))
        assertFalse(tokens.contains(AsnTypes.OTHER_SYMBOL))
        assertEquals(2, tokens.count { it == AsnTypes.LBRACE })
        assertEquals(4, tokens.count { it == AsnTypes.AMPERSAND })
        assertEquals(1, tokens.count { it == AsnTypes.LBRACKET })
    }

    /**
     * Use case: the colors of the new keywords and of the ampersand.
     * Expected: the keywords use the keyword key, the ampersand has no key of its own (the annotator colors it with its field).
     */
    fun testKeywordColors() {
        val highlighter = AsnSyntaxHighlighter()
        listOf(AsnTypes.CLASS_KEYWORD, AsnTypes.UNIQUE_KEYWORD, AsnTypes.SYNTAX_KEYWORD).forEach {
            assertEquals(listOf(AsnSyntaxHighlighter.KEYWORD), highlighter.getTokenHighlights(it).toList())
        }
        assertTrue(highlighter.getTokenHighlights(AsnTypes.AMPERSAND).isEmpty())
    }

    /**
     * Use case: the color of a type field name is derived from a Java color.
     * Expected: it falls back to the key of a class name, the value field to the one of a field.
     */
    fun testFieldColorFallbacks() {
        assertSame(DefaultLanguageHighlighterColors.CLASS_NAME, AsnSyntaxHighlighter.TYPE_FIELD_NAME.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.INSTANCE_FIELD, AsnSyntaxHighlighter.FIELD_NAME.fallbackAttributeKey)
        assertEquals("ASN1_TYPE_FIELD_NAME", AsnSyntaxHighlighter.TYPE_FIELD_NAME.externalName)
    }
}
