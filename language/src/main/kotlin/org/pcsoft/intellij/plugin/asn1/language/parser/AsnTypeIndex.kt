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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Where a type name is looked up: the position the scanner started at and the way to get the [AsnTypeIndex] of the
 * text around it. The index is built lazily, only if a type name that is no builtin type is met at all.
 *
 * @property offset The offset of the position in the text the index is built from.
 * @property index The index of that text.
 */
internal class AsnTypeContext(val offset: Int, val index: () -> AsnTypeIndex)

/**
 * The right hand sides of the type assignments (X.680 clause 16.1) of a text on the token level, per module. The
 * parser has no tree yet while it decides which form a value has, and the tree around the caret is broken during
 * completion, so the type a value belongs to is found by its tokens, also if it is only a reference to a type
 * assignment ([AsnExpectedTypeScanner]). Works on any text: whatever is incomplete or unknown is skipped, never
 * reported.
 */
class AsnTypeIndex private constructor(private val modules: List<Module>) {
    private class Module(val start: Int, val end: Int, val types: Map<String, List<AsnToken>>, val classes: Set<String>)

    private class Token(val type: IElementType, val text: String, val offset: Int)

    /**
     * The tokens of the type the type assignment [name] assigns, in the module [offset] lies in, in text order;
     * `null` if there is no such module or type assignment. With duplicates the first one counts.
     */
    fun typeTokens(offset: Int, name: String): List<AsnToken>? =
        modules.firstOrNull { offset >= it.start && offset <= it.end }?.types?.get(name)

    /**
     * Whether a type assignment named [name] is declared in any module of the text.
     */
    fun declaresType(name: String): Boolean = modules.any { name in it.types }

    /**
     * Whether an information object class assignment (`Name ::= CLASS ...`) named [name] is declared in any module of
     * the text. A declaration whose `::=` or `CLASS` is just being typed counts too, so its objects stay objects.
     */
    fun declaresClass(name: String): Boolean = modules.any { name in it.classes }

    companion object {
        private val IGNORED = setOf(TokenType.WHITE_SPACE, AsnTypes.LINE_COMMENT, AsnTypes.BLOCK_COMMENT)
        private val OPENING = setOf(AsnTypes.LBRACE, AsnTypes.LPAREN, AsnTypes.LBRACKET)
        private val CLOSING = setOf(AsnTypes.RBRACE, AsnTypes.RPAREN, AsnTypes.RBRACKET)
        private val SINGLE_TOKEN_VALUES = setOf(
            AsnTypes.NUMBER, AsnTypes.REAL_NUMBER, AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY,
            AsnTypes.NOT_A_NUMBER, AsnTypes.TRUE, AsnTypes.FALSE, AsnTypes.NULL_KEYWORD, AsnTypes.IDENTIFIER,
        )

        /**
         * The index of [text].
         */
        fun of(text: CharSequence): AsnTypeIndex {
            val tokens = tokensOf(text)
            val modules = ArrayList<Module>()
            var begin = -1
            for ((index, token) in tokens.withIndex()) {
                if (token.type == AsnTypes.BEGIN && begin < 0) {
                    begin = index
                } else if (token.type == AsnTypes.END && begin >= 0) {
                    modules += moduleOf(tokens, begin, index, token.offset)
                    begin = -1
                }
            }
            if (begin >= 0) modules += moduleOf(tokens, begin, tokens.size, Int.MAX_VALUE)
            return AsnTypeIndex(modules)
        }

        private fun tokensOf(text: CharSequence): List<Token> {
            val lexer = AsnLexerAdapter()
            lexer.start(text)
            val tokens = ArrayList<Token>()
            while (true) {
                val type = lexer.tokenType ?: break
                if (type !in IGNORED) {
                    tokens += Token(type, text.subSequence(lexer.tokenStart, lexer.tokenEnd).toString(), lexer.tokenStart)
                }
                lexer.advance()
            }
            return tokens
        }

        /** The module whose `BEGIN` is the token [begin] and whose `END` is the token [end] (exclusive). */
        private fun moduleOf(tokens: List<Token>, begin: Int, end: Int, endOffset: Int): Module {
            val body = tokens.subList(begin + 1, end)
            val types = LinkedHashMap<String, List<AsnToken>>()
            // The names of the type assignments spelled with a lowercase first letter, which can be referenced as a type.
            val lowerTypes = body.indices
                .filter { body[it].type == AsnTypes.IDENTIFIER && body.getOrNull(it + 1)?.type == AsnTypes.ASSIGN }
                .mapTo(HashSet()) { body[it].text }
            var i = 0
            while (i < body.size) {
                val token = body[i]
                i = when {
                    token.type == AsnTypes.IDENTIFIER && body.getOrNull(i + 1)?.type != AsnTypes.ASSIGN ->
                        skipValueAssignment(body, i + 1, lowerTypes)
                    startsValueAssignmentWithWrongName(body, i, lowerTypes) -> skipValueAssignment(body, i + 1, lowerTypes)
                    (token.type == AsnTypes.UPPER_REFERENCE || token.type == AsnTypes.IDENTIFIER) &&
                            body.getOrNull(i + 1)?.type == AsnTypes.ASSIGN -> {
                        val typeEnd = endOfType(body, i + 2, lowerTypes)
                        types.putIfAbsent(
                            token.text,
                            (i + 2 until typeEnd).map { AsnToken(wordType(body, it, i + 2, lowerTypes), body[it].text) },
                        )
                        typeEnd
                    }

                    else -> i + 1
                }
            }
            val classes = body.indices.filter { startsClass(body, it) }.mapTo(HashSet()) { body[it].text }
            return Module(tokens[begin].offset, endOffset, types, classes)
        }

        /**
         * Whether the word at [i] is the name of a class assignment: only the, possibly broken, `::=` stands between it
         * and `CLASS`, or `CLASS` itself is broken and a field list follows (`OPERATION ::= CLAS { &code`).
         */
        private fun startsClass(body: List<Token>, i: Int): Boolean {
            if (body[i].type != AsnTypes.UPPER_REFERENCE && body[i].type != AsnTypes.IDENTIFIER) return false
            var next = i + 1
            while (next <= i + MAX_ASSIGN_PARTS && body.getOrNull(next)?.type in ASSIGN_PARTS) next++
            if (next > i + 1 && body.getOrNull(next)?.type == AsnTypes.CLASS_KEYWORD) return true
            return body.getOrNull(i + 1)?.type == AsnTypes.ASSIGN && body.getOrNull(i + 2)?.type == AsnTypes.UPPER_REFERENCE &&
                    body.getOrNull(i + 3)?.type == AsnTypes.LBRACE && body.getOrNull(i + 4)?.type == AsnTypes.AMPERSAND
        }

        // The tokens an incomplete "::=" consists of, e.g. ":=" or "::".
        private val ASSIGN_PARTS = setOf(AsnTypes.ASSIGN, AsnTypes.COLON, AsnTypes.OTHER_SYMBOL, AsnTypes.BAD_CHARACTER)
        private const val MAX_ASSIGN_PARTS = 3

        /**
         * The token type of the token at [j] of the type that starts at [from]: a word that names a type assignment with
         * a lowercase first letter and stands where a type is written is a type reference, as the parser sees it too.
         */
        private fun wordType(body: List<Token>, j: Int, from: Int, lowerTypes: Set<String>): IElementType {
            val token = body[j]
            if (token.type != AsnTypes.IDENTIFIER || token.text !in lowerTypes) return token.type
            val previous = body.getOrNull(j - 1)?.type
            return if (j == from || previous in REFERENCE_PREDECESSORS) AsnTypes.UPPER_REFERENCE else token.type
        }

        private val REFERENCE_PREDECESSORS = setOf(
            AsnTypes.IDENTIFIER, AsnTypes.OF_KEYWORD, AsnTypes.RBRACKET, AsnTypes.IMPLICIT, AsnTypes.EXPLICIT,
        )

        /**
         * Whether the word at [i] is the name of a value assignment that starts with an uppercase letter
         * (`Limit INTEGER ::= 5`): more words follow up to a `::=`, behind which stands a value, not a type. A word of
         * a builtin type never is such a name.
         */
        private fun startsValueAssignmentWithWrongName(body: List<Token>, i: Int, lowerTypes: Set<String>): Boolean =
            AsnParserUtil.isNameOfValueAssignment(
                { body.getOrNull(i + it)?.type }, { body.getOrNull(i + it)?.text ?: "" }, { it in lowerTypes },
            )

        /**
         * Whether an assignment starts at [i], the same decision the parser takes. Inside brackets it shows that one of
         * them is not closed, so the assignments behind stay known while the one in front is edited.
         */
        private fun startsAssignment(body: List<Token>, i: Int, lowerTypes: Set<String>): Boolean =
            AsnParserUtil.isAssignmentStart(
                { body.getOrNull(i + it)?.type }, { body.getOrNull(i + it)?.text ?: "" }, { it in lowerTypes },
            )

        /**
         * The index behind the type of a type assignment that starts at [from]: the type ends in front of the next
         * assignment, which is a name followed by `::=`, or a lower case name (a value assignment), unless that name
         * is the one of an element type (`SEQUENCE OF name Type`), or in front of the end of the module.
         */
        private fun endOfType(body: List<Token>, from: Int, lowerTypes: Set<String>): Int {
            var depth = 0
            var i = from
            while (i < body.size) {
                val type = body[i].type
                when {
                    type in OPENING -> depth++
                    type in CLOSING -> if (depth > 0) depth--
                    depth > 0 -> if (startsAssignment(body, i, lowerTypes)) return i
                    type == AsnTypes.END || type == AsnTypes.ASSIGN -> return i
                    type == AsnTypes.UPPER_REFERENCE && body.getOrNull(i + 1)?.type == AsnTypes.ASSIGN -> return i
                    startsValueAssignmentWithWrongName(body, i, lowerTypes) -> return i
                    type == AsnTypes.IDENTIFIER && body.getOrNull(i - 1)?.type != AsnTypes.OF_KEYWORD &&
                            !isLowercaseTypeReference(body, i, from, lowerTypes) -> return i
                }
                i++
            }
            return body.size
        }

        /**
         * The index behind the value assignment whose name ends in front of [from]: its type up to `::=` and its
         * value. A name in front of `::=` is missing evidently if another assignment starts first.
         */
        private fun skipValueAssignment(body: List<Token>, from: Int, lowerTypes: Set<String>): Int {
            var depth = 0
            var i = from
            while (i < body.size) {
                val type = body[i].type
                when {
                    type in OPENING -> depth++
                    type in CLOSING -> if (depth > 0) depth--
                    // No "::=" stands inside brackets, so it is the own one, also if a bracket is not closed.
                    type == AsnTypes.ASSIGN -> return skipValue(body, i + 1, lowerTypes)
                    depth > 0 -> Unit
                    type == AsnTypes.END -> return i
                    // The own "::=" is missing and a type assignment follows.
                    i > from && type == AsnTypes.UPPER_REFERENCE && body[i].text !in AsnParserUtil.BUILTIN_TYPE_WORDS &&
                            body.getOrNull(i + 1)?.type == AsnTypes.ASSIGN &&
                            body.getOrNull(i + 2)?.type in AsnParserUtil.TYPE_ONLY_START_TOKENS -> return i
                    // The type of the assignment may be a lowercase reference, `::=` follows it right away.
                    type == AsnTypes.IDENTIFIER && body.getOrNull(i - 1)?.type != AsnTypes.OF_KEYWORD &&
                            !(i == from && body[i].text in lowerTypes) -> return i
                }
                i++
            }
            return body.size
        }

        /**
         * Whether the word at [i] is a reference to a type assignment that is spelled with a lowercase first letter: it
         * is the first word of the type that starts at [from] and the name of a declared type, so it is no next declaration.
         */
        private fun isLowercaseTypeReference(body: List<Token>, i: Int, from: Int, lowerTypes: Set<String>): Boolean =
            i == from && body[i].text in lowerTypes && body.getOrNull(i + 1)?.type != AsnTypes.ASSIGN

        /** The index behind the value that starts at [from]; [from] itself if no value starts there. */
        private fun skipValue(body: List<Token>, from: Int, lowerTypes: Set<String>): Int {
            var i = from
            // The alternatives in front of a chosen value and the types in front of the value of an open type,
            // "a: b: INTEGER : 1".
            while (true) {
                if (body.getOrNull(i)?.type == AsnTypes.IDENTIFIER && body.getOrNull(i + 1)?.type == AsnTypes.COLON) {
                    i += 2
                    continue
                }
                val behindType = AsnParserUtil.behindOpenTypeAt(
                    i, { body.getOrNull(it)?.type }, { body.getOrNull(it)?.text ?: "" },
                )
                if (behindType < 0) break
                i = behindType
            }
            val type = body.getOrNull(i)?.type ?: return body.size
            return when (type) {
                AsnTypes.LBRACE -> skipBraces(body, i, lowerTypes)
                AsnTypes.MINUS -> if (body.getOrNull(i + 1)?.type.let { it == AsnTypes.NUMBER || it == AsnTypes.REAL_NUMBER }) i + 2 else i + 1
                AsnTypes.STRING_START -> skipThrough(body, i + 1, AsnTypes.STRING_END)
                AsnTypes.BINARY_START -> skipThrough(body, i + 1, AsnTypes.BINARY_END)
                in SINGLE_TOKEN_VALUES -> i + 1
                else -> i
            }
        }

        /** The index behind the `}` that closes the `{` at [open], or of the next assignment if it is missing. */
        private fun skipBraces(body: List<Token>, open: Int, lowerTypes: Set<String>): Int {
            var depth = 0
            var i = open
            while (i < body.size) {
                when (body[i].type) {
                    AsnTypes.LBRACE -> depth++
                    AsnTypes.RBRACE -> if (--depth == 0) return i + 1
                    AsnTypes.END -> return i
                    AsnTypes.IDENTIFIER, AsnTypes.UPPER_REFERENCE -> if (startsAssignment(body, i, lowerTypes)) return i
                }
                i++
            }
            return body.size
        }

        /** The index behind the first token of the type [end] at or behind [from]. */
        private fun skipThrough(body: List<Token>, from: Int, end: IElementType): Int {
            var i = from
            while (i < body.size && body[i].type != end) i++
            return minOf(i + 1, body.size)
        }
    }
}
