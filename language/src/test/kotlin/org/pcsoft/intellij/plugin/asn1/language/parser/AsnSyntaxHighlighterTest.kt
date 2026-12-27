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
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.fileTypes.SyntaxHighlighterFactory
import com.intellij.psi.TokenType
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Tests for [AsnSyntaxHighlighter] and its factory: the token to color mapping and the fallback to the standard
 * keys of the color scheme (Java / Kotlin look).
 */
class AsnSyntaxHighlighterTest : BasePlatformTestCase() {
    private val highlighter = AsnSyntaxHighlighter()

    /**
     * Use case: the keywords of the module header, `OPTIONAL`/`DEFAULT` of a `SEQUENCE`/`SET` component and the tag
     * classes `UNIVERSAL`, `APPLICATION` and `PRIVATE`.
     * Expected: they get the keyword key, which falls back to the standard keyword color.
     */
    fun testKeywords() {
        listOf(
            AsnTypes.DEFINITIONS, AsnTypes.BEGIN, AsnTypes.END, AsnTypes.EXPLICIT, AsnTypes.IMPLICIT,
            AsnTypes.AUTOMATIC, AsnTypes.TAGS, AsnTypes.EXTENSIBILITY, AsnTypes.IMPLIED, AsnTypes.INSTRUCTIONS,
            AsnTypes.OPTIONAL_KEYWORD, AsnTypes.DEFAULT_KEYWORD, AsnTypes.UNIVERSAL_KEYWORD, AsnTypes.APPLICATION_KEYWORD,
            AsnTypes.PRIVATE_KEYWORD,
        ).forEach { assertEquals(listOf(AsnSyntaxHighlighter.KEYWORD), highlighter.getTokenHighlights(it).toList()) }
        assertSame(DefaultLanguageHighlighterColors.KEYWORD, AsnSyntaxHighlighter.KEYWORD.fallbackAttributeKey)
    }

    /**
     * Use case: operators, numbers, comments, braces, parentheses and the square brackets of a tag.
     * Expected: the assignment operator `::=` and the constraint operators (including the "@" of a table
     * constraint's relational reference) share the one operator key; every other token type maps to its own key
     * with the matching standard fallback. The colon and the "." of an ObjectClassFieldType share the comma key, see
     * [testCommaColonAndDot].
     */
    fun testOtherTokens() {
        assertEquals(listOf(AsnSyntaxHighlighter.OPERATOR), highlighter.getTokenHighlights(AsnTypes.ASSIGN).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.OPERATOR), highlighter.getTokenHighlights(AsnTypes.RANGE).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.OPERATOR), highlighter.getTokenHighlights(AsnTypes.AT_SIGN).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.NUMBER), highlighter.getTokenHighlights(AsnTypes.NUMBER).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.LINE_COMMENT), highlighter.getTokenHighlights(AsnTypes.LINE_COMMENT).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BLOCK_COMMENT), highlighter.getTokenHighlights(AsnTypes.BLOCK_COMMENT).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.LBRACE).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.RBRACE).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.LPAREN).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.RPAREN).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.LBRACKET).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BRACES), highlighter.getTokenHighlights(AsnTypes.RBRACKET).toList())

        assertSame(DefaultLanguageHighlighterColors.OPERATION_SIGN, AsnSyntaxHighlighter.OPERATOR.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.NUMBER, AsnSyntaxHighlighter.NUMBER.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.LINE_COMMENT, AsnSyntaxHighlighter.LINE_COMMENT.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.BLOCK_COMMENT, AsnSyntaxHighlighter.BLOCK_COMMENT.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.BRACES, AsnSyntaxHighlighter.BRACES.fallbackAttributeKey)
    }

    /**
     * Use case: the comma, the colon of a `CHOICE` value and the "." of an ObjectClassFieldType (X.681 clause 14).
     * Expected: all three share the comma key, distinct from the operator key.
     */
    fun testCommaColonAndDot() {
        assertEquals(listOf(AsnSyntaxHighlighter.COMMA), highlighter.getTokenHighlights(AsnTypes.COMMA).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.COMMA), highlighter.getTokenHighlights(AsnTypes.COLON).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.COMMA), highlighter.getTokenHighlights(AsnTypes.DOT).toList())
        assertSame(DefaultLanguageHighlighterColors.COMMA, AsnSyntaxHighlighter.COMMA.fallbackAttributeKey)
    }

    /**
     * Use case: the literal values of a simple value assignment: real number, string, bit string, octet string and
     * the `TRUE`/`FALSE`/`NULL` keywords.
     * Expected: numbers and quoted literals get their own key, the keyword literals get the keyword key.
     */
    fun testLiteralValueTokens() {
        assertEquals(listOf(AsnSyntaxHighlighter.NUMBER), highlighter.getTokenHighlights(AsnTypes.REAL_NUMBER).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.STRING_START).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.STRING_TEXT).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.STRING_END).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.BINARY_START).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.BINARY_TEXT).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.STRING), highlighter.getTokenHighlights(AsnTypes.BINARY_END).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.KEYWORD), highlighter.getTokenHighlights(AsnTypes.TRUE).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.KEYWORD), highlighter.getTokenHighlights(AsnTypes.FALSE).toList())
        assertEquals(
            listOf(AsnSyntaxHighlighter.KEYWORD),
            highlighter.getTokenHighlights(AsnTypes.NULL_KEYWORD).toList(),
        )
        assertSame(DefaultLanguageHighlighterColors.STRING, AsnSyntaxHighlighter.STRING.fallbackAttributeKey)
    }

    /**
     * Use case: the doubled quote (`""`) inside a string, the only escape sequence of an X.680 cstring.
     * Expected: it gets its own key, with the standard "valid string escape" color as fallback.
     */
    fun testStringEscapeToken() {
        assertEquals(
            listOf(AsnSyntaxHighlighter.VALID_STRING_ESCAPE),
            highlighter.getTokenHighlights(AsnTypes.STRING_ESCAPE).toList(),
        )
        assertSame(
            DefaultLanguageHighlighterColors.VALID_STRING_ESCAPE,
            AsnSyntaxHighlighter.VALID_STRING_ESCAPE.fallbackAttributeKey,
        )
    }

    /**
     * Use case: the colors that are set by the annotator (module name, object identifier arcs, value assignment
     * names).
     * Expected: they fall back to class name, instance field and static field of the standard scheme.
     */
    fun testAnnotatorKeysFallBackToStandardKeys() {
        assertSame(DefaultLanguageHighlighterColors.CLASS_NAME, AsnSyntaxHighlighter.MODULE_NAME.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.INSTANCE_FIELD, AsnSyntaxHighlighter.OID_ARC_NAME.fallbackAttributeKey)
        assertSame(DefaultLanguageHighlighterColors.STATIC_FIELD, AsnSyntaxHighlighter.VALUE_NAME.fallbackAttributeKey)
    }

    /**
     * Use case: characters the lexer cannot assign and tokens without own color.
     * Expected: bad characters are highlighted as such, names and symbols get no key.
     */
    fun testBadCharactersAndUncoloredTokens() {
        assertEquals(listOf(AsnSyntaxHighlighter.BAD_CHARACTER), highlighter.getTokenHighlights(AsnTypes.BAD_CHARACTER).toList())
        assertEquals(listOf(AsnSyntaxHighlighter.BAD_CHARACTER), highlighter.getTokenHighlights(TokenType.BAD_CHARACTER).toList())
        assertSame(HighlighterColors.BAD_CHARACTER, AsnSyntaxHighlighter.BAD_CHARACTER.fallbackAttributeKey)
        assertTrue(highlighter.getTokenHighlights(AsnTypes.IDENTIFIER).isEmpty())
        assertTrue(highlighter.getTokenHighlights(AsnTypes.OTHER_SYMBOL).isEmpty())
    }

    /**
     * Use case: the keywords, special values and operators of constraints, and the minus sign of a number.
     * Expected: words get the keyword key, operators (the minus sign included) the operator key with the standard
     * operator color.
     */
    fun testConstraintTokens() {
        listOf(
            AsnTypes.SIZE_KEYWORD, AsnTypes.FROM_KEYWORD, AsnTypes.PATTERN_KEYWORD, AsnTypes.SETTINGS_KEYWORD,
            AsnTypes.INCLUDES_KEYWORD, AsnTypes.WITH_KEYWORD, AsnTypes.COMPONENT_KEYWORD, AsnTypes.COMPONENTS_KEYWORD,
            AsnTypes.PRESENT_KEYWORD, AsnTypes.ABSENT_KEYWORD, AsnTypes.MIN_KEYWORD, AsnTypes.MAX_KEYWORD,
            AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD, AsnTypes.EXCEPT_KEYWORD, AsnTypes.ALL_KEYWORD,
            AsnTypes.CONTAINING_KEYWORD, AsnTypes.ENCODED_KEYWORD, AsnTypes.BY_KEYWORD, AsnTypes.CONSTRAINED_KEYWORD,
            AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY, AsnTypes.NOT_A_NUMBER,
        ).forEach { assertEquals(listOf(AsnSyntaxHighlighter.KEYWORD), highlighter.getTokenHighlights(it).toList()) }
        listOf(
            AsnTypes.RANGE, AsnTypes.ELLIPSIS, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.LESS, AsnTypes.EXCLAMATION,
            AsnTypes.MINUS,
        ).forEach { assertEquals(listOf(AsnSyntaxHighlighter.OPERATOR), highlighter.getTokenHighlights(it).toList()) }
        assertSame(DefaultLanguageHighlighterColors.OPERATION_SIGN, AsnSyntaxHighlighter.OPERATOR.fallbackAttributeKey)
    }

    /**
     * Use case: a documentation comment, opened the JavaDoc way.
     * Expected: it gets its own key, which falls back to the Javadoc color of the standard scheme.
     */
    fun testDocComment() {
        assertEquals(
            listOf(AsnSyntaxHighlighter.DOC_COMMENT),
            highlighter.getTokenHighlights(AsnHighlightingLexer.DOC_COMMENT).toList(),
        )
        assertSame(DefaultLanguageHighlighterColors.DOC_COMMENT, AsnSyntaxHighlighter.DOC_COMMENT.fallbackAttributeKey)
    }

    /**
     * Use case: the colors of a tag of a documentation comment and of the name behind it.
     * Expected: both fall back to the colors the IDE uses for documentation tags.
     */
    fun testDocCommentTagKeys() {
        assertSame(
            DefaultLanguageHighlighterColors.DOC_COMMENT_TAG,
            AsnSyntaxHighlighter.DOC_COMMENT_TAG.fallbackAttributeKey,
        )
        assertSame(
            DefaultLanguageHighlighterColors.DOC_COMMENT_TAG_VALUE,
            AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE.fallbackAttributeKey,
        )
    }

    /**
     * Use case: the platform asks for the highlighter of an ASN.1 file.
     * Expected: the factory is registered and delivers an [AsnSyntaxHighlighter] with the highlighting lexer.
     */
    fun testFactoryIsRegistered() {
        val created = SyntaxHighlighterFactory.getSyntaxHighlighter(AsnFileType, project, null)
        assertTrue(created is AsnSyntaxHighlighter)
        assertTrue(created!!.highlightingLexer is AsnHighlightingLexer)
        assertTrue(AsnSyntaxHighlighterFactory().getSyntaxHighlighter(project, null) is AsnSyntaxHighlighter)
    }
}
