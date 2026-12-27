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
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.HighlighterColors
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Lexer based syntax highlighting. All keys fall back to the standard keys of the IntelliJ color scheme, so the
 * ASN.1 colors follow the Java / Kotlin look of the active scheme. Names that depend on the PSI context (module
 * name, object identifier arcs) are colored by the [AsnAnnotator].
 */
class AsnSyntaxHighlighter : SyntaxHighlighterBase() {
    override fun getHighlightingLexer(): Lexer = AsnHighlightingLexer()

    override fun getTokenHighlights(tokenType: IElementType): Array<TextAttributesKey> = when (tokenType) {
        AsnTypes.DEFINITIONS, AsnTypes.BEGIN, AsnTypes.END, AsnTypes.EXPLICIT, AsnTypes.IMPLICIT,
        AsnTypes.AUTOMATIC, AsnTypes.TAGS, AsnTypes.EXTENSIBILITY, AsnTypes.IMPLIED, AsnTypes.INSTRUCTIONS,
        AsnTypes.TRUE, AsnTypes.FALSE, AsnTypes.NULL_KEYWORD, AsnTypes.OPTIONAL_KEYWORD, AsnTypes.DEFAULT_KEYWORD,
        AsnTypes.OF_KEYWORD, AsnTypes.SIZE_KEYWORD, AsnTypes.FROM_KEYWORD, AsnTypes.PATTERN_KEYWORD,
        AsnTypes.SETTINGS_KEYWORD, AsnTypes.INCLUDES_KEYWORD, AsnTypes.WITH_KEYWORD, AsnTypes.COMPONENT_KEYWORD,
        AsnTypes.COMPONENTS_KEYWORD, AsnTypes.PRESENT_KEYWORD, AsnTypes.ABSENT_KEYWORD, AsnTypes.MIN_KEYWORD,
        AsnTypes.MAX_KEYWORD, AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD, AsnTypes.EXCEPT_KEYWORD,
        AsnTypes.ALL_KEYWORD, AsnTypes.CONTAINING_KEYWORD, AsnTypes.ENCODED_KEYWORD, AsnTypes.BY_KEYWORD,
        AsnTypes.CONSTRAINED_KEYWORD, AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY, AsnTypes.NOT_A_NUMBER,
        AsnTypes.UNIVERSAL_KEYWORD, AsnTypes.APPLICATION_KEYWORD, AsnTypes.PRIVATE_KEYWORD,
        AsnTypes.CLASS_KEYWORD, AsnTypes.UNIQUE_KEYWORD, AsnTypes.SYNTAX_KEYWORD ->
            KEYWORD_KEYS

        AsnTypes.ASSIGN,
        AsnTypes.RANGE, AsnTypes.ELLIPSIS, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.LESS, AsnTypes.EXCLAMATION,
        AsnTypes.MINUS, AsnTypes.AT_SIGN ->
            OPERATOR_KEYS

        AsnTypes.NUMBER, AsnTypes.REAL_NUMBER -> NUMBER_KEYS
        AsnTypes.STRING_START, AsnTypes.STRING_TEXT, AsnTypes.STRING_END,
        AsnTypes.BINARY_START, AsnTypes.BINARY_TEXT, AsnTypes.BINARY_END ->
            STRING_KEYS
        AsnTypes.STRING_ESCAPE -> VALID_STRING_ESCAPE_KEYS
        AsnTypes.LINE_COMMENT -> LINE_COMMENT_KEYS
        AsnTypes.BLOCK_COMMENT -> BLOCK_COMMENT_KEYS
        AsnHighlightingLexer.DOC_COMMENT -> DOC_COMMENT_KEYS
        AsnTypes.LBRACE, AsnTypes.RBRACE, AsnTypes.LPAREN, AsnTypes.RPAREN, AsnTypes.LBRACKET, AsnTypes.RBRACKET ->
            BRACES_KEYS
        AsnTypes.COMMA, AsnTypes.COLON, AsnTypes.DOT -> COMMA_KEYS
        AsnTypes.BAD_CHARACTER, TokenType.BAD_CHARACTER -> BAD_CHARACTER_KEYS
        else -> EMPTY_KEYS
    }

    /**
     * The text attribute keys of the ASN.1 language.
     */
    companion object {
        /**
         * Documentation comments `/** ... */`, colored like a Javadoc comment of the active scheme.
         */
        @JvmField
        val DOC_COMMENT: TextAttributesKey =
            createTextAttributesKey("ASN1_DOC_COMMENT", DefaultLanguageHighlighterColors.DOC_COMMENT)

        private val DOC_COMMENT_KEYS = arrayOf(DOC_COMMENT)

        /**
         * A tag of a documentation comment such as `@field` (set by the [AsnDocCommentAnnotator]).
         */
        @JvmField
        val DOC_COMMENT_TAG: TextAttributesKey =
            createTextAttributesKey("ASN1_DOC_COMMENT_TAG", DefaultLanguageHighlighterColors.DOC_COMMENT_TAG)

        /**
         * The name behind `@ref` or `@field` in a documentation comment (set by the [AsnDocCommentAnnotator]).
         */
        @JvmField
        val DOC_COMMENT_TAG_VALUE: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_TAG_VALUE",
            DefaultLanguageHighlighterColors.DOC_COMMENT_TAG_VALUE,
        )

        /** Bold text of the Markdown of a documentation comment. */
        @JvmField
        val DOC_COMMENT_BOLD: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_BOLD",
            DefaultLanguageHighlighterColors.DOC_COMMENT,
        )

        /** Italic text of the Markdown of a documentation comment. */
        @JvmField
        val DOC_COMMENT_ITALIC: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_ITALIC",
            DefaultLanguageHighlighterColors.DOC_COMMENT,
        )

        /** Struck through text of the Markdown of a documentation comment. */
        @JvmField
        val DOC_COMMENT_STRIKETHROUGH: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_STRIKETHROUGH",
            DefaultLanguageHighlighterColors.DOC_COMMENT,
        )

        /** Code of the Markdown of a documentation comment. */
        @JvmField
        val DOC_COMMENT_CODE: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_CODE",
            DefaultLanguageHighlighterColors.DOC_COMMENT_MARKUP,
        )

        /** A link of the Markdown of a documentation comment. */
        @JvmField
        val DOC_COMMENT_LINK: TextAttributesKey = createTextAttributesKey(
            "ASN1_DOC_COMMENT_LINK",
            DefaultLanguageHighlighterColors.DOC_COMMENT,
        )

        /**
         * Keywords such as `DEFINITIONS`, `BEGIN`, `AUTOMATIC` or the tag classes `UNIVERSAL`, `APPLICATION` and
         * `PRIVATE`.
         */
        @JvmField
        val KEYWORD: TextAttributesKey = createTextAttributesKey("ASN1_KEYWORD", DefaultLanguageHighlighterColors.KEYWORD)

        /**
         * All operators: the assignment operator `::=`, the operators of constraints (`..`, `...`,
         * `|`, `^`, `<` and `!`), the "@" of a table constraint's relational reference and the minus sign in front
         * of a number. Neither the colon nor the "." carry this key, see [COMMA].
         */
        @JvmField
        val OPERATOR: TextAttributesKey =
            createTextAttributesKey("ASN1_OPERATOR", DefaultLanguageHighlighterColors.OPERATION_SIGN)

        /**
         * Numbers.
         */
        @JvmField
        val NUMBER: TextAttributesKey = createTextAttributesKey("ASN1_NUMBER", DefaultLanguageHighlighterColors.NUMBER)

        /**
         * Line comments `-- ...`.
         */
        @JvmField
        val LINE_COMMENT: TextAttributesKey =
            createTextAttributesKey("ASN1_LINE_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT)

        /**
         * Block comments `/* ... */`.
         */
        @JvmField
        val BLOCK_COMMENT: TextAttributesKey =
            createTextAttributesKey("ASN1_BLOCK_COMMENT", DefaultLanguageHighlighterColors.BLOCK_COMMENT)

        /**
         * All braces: curly braces `{ }`, parentheses `( )` and the brackets `[ ]` of a tag.
         */
        @JvmField
        val BRACES: TextAttributesKey = createTextAttributesKey("ASN1_BRACES", DefaultLanguageHighlighterColors.BRACES)

        /**
         * The comma `,` separating the entries of a list, e.g. a named bit list, the colon `:` of a CHOICE value
         * and the "." that separates an information object class from one of its fields (X.681 clause 14, e.g. the
         * "." of `OPERATION.&ArgumentType`). Neither a brace nor an operator.
         */
        @JvmField
        val COMMA: TextAttributesKey = createTextAttributesKey("ASN1_COMMA", DefaultLanguageHighlighterColors.COMMA)

        /**
         * The name of a module in its definition (set by the annotator).
         */
        @JvmField
        val MODULE_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_MODULE_NAME", DefaultLanguageHighlighterColors.CLASS_NAME)

        /**
         * Name of an arc of an object identifier, e.g. `iso`, `dod` (set by the annotator).
         */
        @JvmField
        val OID_ARC_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_OID_ARC_NAME", DefaultLanguageHighlighterColors.INSTANCE_FIELD)

        /**
         * The name of a value assignment, e.g. `myOid` in `myOid OBJECT IDENTIFIER ::= { ... }`, and every
         * reference to it (set by the annotators).
         */
        @JvmField
        val VALUE_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_VALUE_NAME", DefaultLanguageHighlighterColors.STATIC_FIELD)

        /**
         * The name of a type assignment, e.g. `Color` in `Color ::= ENUMERATED { red, green }`, and every reference
         * to it (set by the annotators). Looks like the name of a Java class.
         */
        @JvmField
        val TYPE_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_TYPE_NAME", DefaultLanguageHighlighterColors.CLASS_NAME)

        /**
         * The name of an information object class (`Operation ::= CLASS { ... }`) and every reference to it, also the
         * one in front of an object (set by the [AsnAnnotator] and the [AsnNameHighlightingAnnotator]). A class is no
         * type, so it has its own key and its own color setting; it starts like [TYPE_NAME] (the class name of the
         * language defaults) and can be changed on its own.
         */
        @JvmField
        val CLASS_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_CLASS_NAME", DefaultLanguageHighlighterColors.CLASS_NAME)

        /**
         * The name of a component of a `SEQUENCE`, `SET` or `CHOICE` type or of the element of a `SEQUENCE OF`/
         * `SET OF` type, and every reference to it (set by the [AsnNameHighlightingAnnotator]).
         */
        @JvmField
        val FIELD_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_FIELD_NAME", DefaultLanguageHighlighterColors.INSTANCE_FIELD)

        /**
         * The name of a type field of an information object class, e.g. `&Argument` (the ampersand included), and
         * every reference to it in the `WITH SYNTAX` list (set by the [AsnNameHighlightingAnnotator]). Looks like a
         * generic type parameter in Java: the platform has no such key to fall back to, so the default color is
         * bundled in `colorSchemes/ASN1.xml` / `ASN1Darcula.xml`.
         */
        @JvmField
        val TYPE_FIELD_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_TYPE_FIELD_NAME", DefaultLanguageHighlighterColors.CLASS_NAME)

        /**
         * The name of an information object (`read OPERATION ::= { ... }`) and every reference to it (set by the
         * [AsnNameHighlightingAnnotator]). An object is no value but a concrete form of its class (a type level
         * description that is never encoded), so it looks like the name of a Java class, in italics: the foreground
         * comes from the fallback [DefaultLanguageHighlighterColors.CLASS_NAME], the italic font is bundled in
         * `colorSchemes/ASN1.xml` / `ASN1Darcula.xml` (Java's own "abstract class" key belongs to the Java plugin, which
         * `language` must not depend on). Its own key, so the color can be changed on its own.
         */
        @JvmField
        val OBJECT_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_OBJECT_NAME", DefaultLanguageHighlighterColors.CLASS_NAME)

        /**
         * The name of an information object set (`Operations OPERATION ::= { read | write }`) and every reference to it
         * (set by the [AsnNameHighlightingAnnotator]). A set looks like an object, the same color in italics, and is
         * additionally bold: the foreground comes from the fallback [OBJECT_NAME], the font is bundled in
         * `colorSchemes/ASN1.xml` / `ASN1Darcula.xml`. Its own key, so the color can be changed on its own.
         */
        @JvmField
        val OBJECT_SET_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_OBJECT_SET_NAME", OBJECT_NAME)

        /**
         * The name of an enumeration item or of a named bit / named number, and every reference to it (set by the
         * [AsnNameHighlightingAnnotator]).
         */
        @JvmField
        val CONSTANT_NAME: TextAttributesKey =
            createTextAttributesKey("ASN1_CONSTANT_NAME", DefaultLanguageHighlighterColors.CONSTANT)

        /**
         * String, bit string and octet string literals, e.g. `"Hello"`, `'101'B` or `'A0'H`.
         */
        @JvmField
        val STRING: TextAttributesKey = createTextAttributesKey("ASN1_STRING", DefaultLanguageHighlighterColors.STRING)

        /**
         * The doubled quote (`""`) inside a string, the only escape sequence of an X.680 cstring.
         */
        @JvmField
        val VALID_STRING_ESCAPE: TextAttributesKey =
            createTextAttributesKey("ASN1_VALID_STRING_ESCAPE", DefaultLanguageHighlighterColors.VALID_STRING_ESCAPE)

        /**
         * Characters the lexer cannot assign to any token.
         */
        @JvmField
        val BAD_CHARACTER: TextAttributesKey =
            createTextAttributesKey("ASN1_BAD_CHARACTER", HighlighterColors.BAD_CHARACTER)

        /**
         * An unresolved reference, e.g. a `namedBitValueRef` or `definedValue` whose name cannot be resolved (set
         * by the annotator). Its own default (plain red letters, no underline, the same way Java shows an
         * unresolved symbol) is bundled in `colorSchemes/ASN1.xml` / `ASN1Darcula.xml`, not inherited from another
         * key's fallback chain, so it can never end up looking like an unrelated key (e.g. a keyword) depending on
         * what the active scheme does or does not define for that other key.
         */
        @JvmField
        val UNRESOLVED_REFERENCE: TextAttributesKey = createTextAttributesKey("ASN1_UNRESOLVED_REFERENCE")

        /**
         * An unused declaration, e.g. a `namedBit`, `enumerationItem`, `componentType` or `valueAssignment` with
         * no usage site referencing it (set by the annotator). Its own default (grey, struck through, the same
         * way Java shows an unused symbol) is bundled in `colorSchemes/ASN1.xml` / `ASN1Darcula.xml`, not
         * inherited from another key's fallback chain, for the same reason as [UNRESOLVED_REFERENCE].
         */
        @JvmField
        val UNUSED_DECLARATION: TextAttributesKey = createTextAttributesKey("ASN1_UNUSED_DECLARATION")

        private val KEYWORD_KEYS = arrayOf(KEYWORD)
        private val NUMBER_KEYS = arrayOf(NUMBER)
        private val OPERATOR_KEYS = arrayOf(OPERATOR)
        private val STRING_KEYS = arrayOf(STRING)
        private val VALID_STRING_ESCAPE_KEYS = arrayOf(VALID_STRING_ESCAPE)
        private val LINE_COMMENT_KEYS = arrayOf(LINE_COMMENT)
        private val BLOCK_COMMENT_KEYS = arrayOf(BLOCK_COMMENT)
        private val BRACES_KEYS = arrayOf(BRACES)
        private val COMMA_KEYS = arrayOf(COMMA)
        private val BAD_CHARACTER_KEYS = arrayOf(BAD_CHARACTER)
        private val EMPTY_KEYS = emptyArray<TextAttributesKey>()
    }
}
