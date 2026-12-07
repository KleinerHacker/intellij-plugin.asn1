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

import com.intellij.lang.PsiBuilder
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * One significant token (neither whitespace nor comment) in front of a position.
 *
 * @property type The token type.
 * @property text The token text.
 */
class AsnToken(val type: IElementType, val text: String)

/**
 * The significant tokens in front of a position, addressed by their distance to it: `1` is the token directly in
 * front, `2` the one before that. Read lazily and at most [MAX_LOOKBEHIND] tokens far. Works on plain tokens, so it
 * serves the parser, which has no tree yet, as well as completion, where the tree around the caret is broken.
 */
class AsnPrecedingTokens private constructor(tokens: Sequence<AsnToken>) {
    private val remaining = tokens.take(MAX_LOOKBEHIND).iterator()
    private val read = ArrayList<AsnToken>()

    /**
     * The token [distance] significant tokens in front of the position, or `null` if there is none.
     */
    operator fun get(distance: Int): AsnToken? {
        if (distance < 1) return null
        while (read.size < distance && remaining.hasNext()) read.add(remaining.next())
        return read.getOrNull(distance - 1)
    }

    /**
     * The type of the token at [distance], or `null` if there is none.
     */
    fun typeAt(distance: Int): IElementType? = get(distance)?.type

    companion object {
        private const val MAX_LOOKBEHIND = 10_000

        /**
         * The tokens in front of the current token of [builder].
         */
        fun of(builder: PsiBuilder): AsnPrecedingTokens = AsnPrecedingTokens(
            sequence {
                var step = -1
                while (true) {
                    val type = builder.rawLookup(step) ?: break
                    if (type != TokenType.WHITE_SPACE && type != AsnTypes.LINE_COMMENT && type != AsnTypes.BLOCK_COMMENT) {
                        val start = builder.rawTokenTypeStart(step)
                        val end = builder.rawTokenTypeStart(step + 1)
                        yield(AsnToken(type, builder.originalText.subSequence(start, end).toString()))
                    }
                    step--
                }
            },
        )

        /**
         * The tokens in front of the leaf [position].
         */
        fun of(position: PsiElement): AsnPrecedingTokens = AsnPrecedingTokens(
            generateSequence(PsiTreeUtil.prevLeaf(position, true)) { PsiTreeUtil.prevLeaf(it, true) }
                .filterNot { it is PsiWhiteSpace || it is PsiComment || it.textLength == 0 }
                .mapNotNull { leaf -> leaf.node?.let { AsnToken(it.elementType, leaf.text) } },
        )
    }
}

/**
 * The type a value is expected to have.
 *
 * @property builtinType The builtin type, or `null` if the type is not a builtin type.
 * @property declaredNames The names declared in the braces of the type: components, enumeration items or named bits.
 */
class AsnExpectedType(val builtinType: AsnBuiltinType?, val declaredNames: List<String>)

/**
 * Determines the type expected at a value position from the tokens in front of it, the token level counterpart of
 * `AsnComponentTypeSupport.governingTypeNotation`. A value follows `::=` or `DEFAULT`, which name the type directly,
 * or a component name or `alternative:` inside another value, whose type is looked up in the type of that value.
 * Anything incomplete or unexpected yields `null`.
 */
object AsnExpectedTypeScanner {
    private class ScannedType(val words: List<String>, val list: Int?) {
        val builtinType: AsnBuiltinType? = AsnBuiltinType.ofPhrase(words.joinToString(" "))
    }

    private val TYPE_WORDS = setOf(AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD)
    private val COMPONENT_OWNERS = setOf(AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.CHOICE)

    /**
     * The type of the value that starts at distance [valueStart] in [tokens]; `0` is the position itself. Returns
     * `null` if that is not a value position or the type cannot be determined.
     */
    fun typeOfValueAt(tokens: AsnPrecedingTokens, valueStart: Int = 0): AsnExpectedType? {
        val path = ArrayList<String>()
        var start = valueStart
        while (true) {
            val before = start + 1
            when (tokens.typeAt(before)) {
                AsnTypes.ASSIGN, AsnTypes.DEFAULT_KEYWORD -> {
                    var type = typeEndingBefore(tokens, before) ?: return null
                    for (name in path.asReversed()) type = componentType(tokens, type, name) ?: return null
                    val names = entries(tokens, type).mapNotNull { tokens[it]?.text }.toList()
                    return AsnExpectedType(type.builtinType, names)
                }

                AsnTypes.COLON -> {
                    val name = tokens[before + 1]?.takeIf { it.type == AsnTypes.IDENTIFIER } ?: return null
                    path.add(name.text)
                    start = before + 1
                }

                AsnTypes.IDENTIFIER -> {
                    val separator = tokens.typeAt(before + 1)
                    if (separator != AsnTypes.LBRACE && separator != AsnTypes.COMMA) return null
                    path.add(tokens[before]?.text ?: return null)
                    start = enclosingBrace(tokens, before) ?: return null
                }

                else -> return null
            }
        }
    }

    /**
     * The distance of the `{` that encloses the token at distance [from], or `null` if it is not inside braces.
     * Applied to a `}`, this is its matching `{`.
     */
    fun enclosingBrace(tokens: AsnPrecedingTokens, from: Int): Int? {
        var depth = 0
        var distance = from + 1
        while (true) {
            when (tokens.typeAt(distance) ?: return null) {
                AsnTypes.RBRACE -> depth++
                AsnTypes.LBRACE -> if (depth == 0) return distance else depth--
                AsnTypes.BEGIN, AsnTypes.END -> return null
                AsnTypes.ASSIGN -> if (depth == 0) return null
            }
            distance++
        }
    }

    private fun typeEndingBefore(tokens: AsnPrecedingTokens, anchor: Int): ScannedType? {
        var distance = anchor + 1
        var list: Int? = null
        if (tokens.typeAt(distance) == AsnTypes.RBRACE) {
            list = enclosingBrace(tokens, distance) ?: return null
            distance = list + 1
        }
        val words = ArrayList<String>()
        while (tokens.typeAt(distance) in TYPE_WORDS) {
            words.add(tokens[distance]?.text ?: break)
            distance++
        }
        return if (words.isEmpty()) null else ScannedType(words.asReversed(), list)
    }

    private fun componentType(tokens: AsnPrecedingTokens, owner: ScannedType, name: String): ScannedType? {
        if (owner.builtinType !in COMPONENT_OWNERS) return null
        var distance = (entries(tokens, owner).firstOrNull { tokens[it]?.text == name } ?: return null) - 1
        val words = ArrayList<String>()
        while (tokens.typeAt(distance) in TYPE_WORDS) {
            words.add(tokens[distance]?.text ?: break)
            distance--
        }
        if (words.isEmpty()) return null
        return ScannedType(words, distance.takeIf { tokens.typeAt(it) == AsnTypes.LBRACE })
    }

    /** The distances of the names that start an entry of the braces of [type]. */
    private fun entries(tokens: AsnPrecedingTokens, type: ScannedType): Sequence<Int> = sequence {
        var distance = (type.list ?: return@sequence) - 1
        var depth = 0
        var atEntryStart = true
        while (distance >= 1) {
            when (val tokenType = tokens.typeAt(distance)) {
                AsnTypes.LBRACE -> depth++
                AsnTypes.RBRACE -> if (depth == 0) return@sequence else depth--
                else -> if (depth == 0) {
                    if (atEntryStart && tokenType == AsnTypes.IDENTIFIER) yield(distance)
                    atEntryStart = tokenType == AsnTypes.COMMA
                }
            }
            distance--
        }
    }
}
