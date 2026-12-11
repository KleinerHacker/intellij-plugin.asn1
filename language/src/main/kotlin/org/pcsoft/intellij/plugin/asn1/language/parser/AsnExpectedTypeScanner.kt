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
 * @property elementName The name of the element type of a `SEQUENCE OF`/`SET OF`, if it has one.
 * @property elementType The element type of a `SEQUENCE OF`/`SET OF`.
 */
class AsnExpectedType(
    val builtinType: AsnBuiltinType?,
    val declaredNames: List<String>,
    val elementName: String? = null,
    val elementType: AsnExpectedType? = null,
)

/**
 * The constraint a position is written in.
 *
 * @property type The type the values of the constraint belong to, or `null` if it cannot be determined.
 * @property parenthesis The distance of the `(` that opens the innermost parentheses around the position.
 * @property alphabet Whether the position lies inside a permitted alphabet (`FROM`).
 */
class AsnConstraintContext(val type: AsnExpectedType?, val parenthesis: Int, val alphabet: Boolean)

/**
 * Determines the type expected at a value position from the tokens in front of it, the token level counterpart of
 * `AsnComponentTypeSupport.governingTypeNotation`. A value follows `::=` or `DEFAULT`, which name the type directly,
 * or a component name or `alternative:` inside another value, whose type is looked up in the type of that value, or
 * it is an element of a `SEQUENCE OF`/`SET OF` value, behind its `{` or a `,`. Inside a constraint the type is the
 * constrained one, or the one the surrounding `SIZE`, `FROM`, `WITH COMPONENT` etc. stands for. Anything incomplete
 * or unexpected yields `null`.
 */
object AsnExpectedTypeScanner {
    private class ScannedType(
        val builtinType: AsnBuiltinType?,
        val list: Int?,
        val elementName: String? = null,
        val element: ScannedType? = null,
    )

    private val TYPE_WORDS = setOf(AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD)

    // The tokens between the brackets of a tag (X.680 (07/2002) clause 30.1) and the modes behind it.
    private val TAG_CONTENT = setOf(
        AsnTypes.UNIVERSAL_KEYWORD, AsnTypes.APPLICATION_KEYWORD, AsnTypes.PRIVATE_KEYWORD, AsnTypes.NUMBER,
        AsnTypes.MINUS, AsnTypes.IDENTIFIER,
    )
    private val TAG_MODES = setOf(AsnTypes.IMPLICIT, AsnTypes.EXPLICIT)
    private val COMPONENT_OWNERS = setOf(AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.CHOICE)

    // The tokens that may stand directly in front of a value inside a constraint.
    private val CONSTRAINT_OPERATORS = setOf(
        AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD, AsnTypes.EXCEPT_KEYWORD,
        AsnTypes.RANGE, AsnTypes.LESS,
    )

    /**
     * The type of the value that starts at distance [valueStart] in [tokens]; `0` is the position itself. Returns
     * `null` if that is not a value position or the type cannot be determined.
     */
    fun typeOfValueAt(tokens: AsnPrecedingTokens, valueStart: Int = 0): AsnExpectedType? {
        // From the value outwards: a name per component or alternative, null per unnamed list element.
        val path = ArrayList<String?>()
        var start = valueStart
        while (true) {
            val before = start + 1
            when (tokens.typeAt(before)) {
                AsnTypes.ASSIGN, AsnTypes.DEFAULT_KEYWORD ->
                    return resolve(tokens, typeEndingBefore(tokens, before), path)

                AsnTypes.LPAREN -> return resolve(tokens, constraintType(tokens, before), path)

                in CONSTRAINT_OPERATORS ->
                    return resolve(tokens, enclosingParenthesis(tokens, before)?.let { constraintType(tokens, it) }, path)

                AsnTypes.PATTERN_KEYWORD, AsnTypes.SETTINGS_KEYWORD ->
                    return resolve(tokens, ScannedType(AsnBuiltinType.UTF8_STRING, null), path)

                AsnTypes.BY_KEYWORD -> return resolve(tokens, ScannedType(AsnBuiltinType.OBJECT_IDENTIFIER, null), path)

                AsnTypes.EXCLAMATION -> return resolve(tokens, ScannedType(AsnBuiltinType.INTEGER, null), path)

                AsnTypes.COLON -> {
                    val name = tokens[before + 1]?.takeIf { it.type == AsnTypes.IDENTIFIER } ?: return null
                    path.add(name.text)
                    start = before + 1
                }

                AsnTypes.IDENTIFIER -> {
                    val separator = tokens.typeAt(before + 1)
                    // A "}" is an entry whose "," is still missing.
                    if (separator != AsnTypes.LBRACE && separator != AsnTypes.COMMA && separator != AsnTypes.RBRACE) {
                        return null
                    }
                    path.add(tokens[before]?.text ?: return null)
                    start = enclosingBrace(tokens, before) ?: return null
                }

                AsnTypes.LBRACE -> {
                    path.add(null)
                    start = before
                }

                AsnTypes.COMMA -> {
                    val opener = enclosingOpener(tokens, before) ?: return null
                    // The "," in front of an extension addition of a constraint.
                    if (tokens.typeAt(opener) == AsnTypes.LPAREN) {
                        return resolve(tokens, constraintType(tokens, opener), path)
                    }
                    path.add(null)
                    start = opener
                }

                // The previous list element has no "," behind it yet; its braces are skipped as a whole.
                AsnTypes.RBRACE -> {
                    path.add(null)
                    start = enclosingBrace(tokens, start) ?: return null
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

    /**
     * The constraint the position at distance [from] is written in, or `null` if it is not inside one.
     */
    fun constraintContextAt(tokens: AsnPrecedingTokens, from: Int = 0): AsnConstraintContext? {
        val parenthesis = enclosingParenthesis(tokens, from) ?: return null
        val type = constraintType(tokens, parenthesis)
        var alphabet = false
        var current: Int? = parenthesis
        while (current != null) {
            val keyword = tokens.typeAt(current + 1)
            if (keyword == AsnTypes.SIZE_KEYWORD) break
            if (keyword == AsnTypes.FROM_KEYWORD) {
                alphabet = true
                break
            }
            current = enclosingParenthesis(tokens, current)
        }
        // A parenthesis without a determinable type that no other one surrounds belongs to something else, e.g. to a
        // named bit "urgent(0)".
        if (type == null && enclosingParenthesis(tokens, parenthesis) == null) return null
        return AsnConstraintContext(type?.let { expectedType(tokens, it) }, parenthesis, alphabet)
    }

    /**
     * The distance of the `(` or `{` that encloses the token at distance [from], or `null` if there is none.
     */
    fun enclosingOpener(tokens: AsnPrecedingTokens, from: Int): Int? {
        var depth = 0
        var distance = from + 1
        while (true) {
            when (tokens.typeAt(distance) ?: return null) {
                AsnTypes.RBRACE, AsnTypes.RPAREN -> depth++
                AsnTypes.LBRACE, AsnTypes.LPAREN -> if (depth == 0) return distance else depth--
                AsnTypes.BEGIN, AsnTypes.END -> return null
                AsnTypes.ASSIGN -> if (depth == 0) return null
            }
            distance++
        }
    }

    private fun enclosingParenthesis(tokens: AsnPrecedingTokens, from: Int): Int? {
        var current = enclosingOpener(tokens, from)
        // Braces of a value inside a constraint, e.g. "({ 1, 2 })", are stepped over.
        while (current != null && tokens.typeAt(current) != AsnTypes.LPAREN) {
            current = enclosingOpener(tokens, current)
        }
        return current
    }

    /** The type the values directly inside the constraint opened at distance [parenthesis] belong to. */
    private fun constraintType(tokens: AsnPrecedingTokens, parenthesis: Int): ScannedType? {
        val before = parenthesis + 1
        fun outer(from: Int): ScannedType? = enclosingParenthesis(tokens, from)?.let { constraintType(tokens, it) }
        return when (tokens.typeAt(before)) {
            AsnTypes.SIZE_KEYWORD -> ScannedType(AsnBuiltinType.INTEGER, null)
            AsnTypes.FROM_KEYWORD -> outer(before)
            AsnTypes.COMPONENT_KEYWORD -> outer(before)?.element
            AsnTypes.LPAREN, AsnTypes.COMMA, in CONSTRAINT_OPERATORS ->
                if (enclosingOpener(tokens, parenthesis)?.let(tokens::typeAt) == AsnTypes.LPAREN) outer(parenthesis) else null

            AsnTypes.IDENTIFIER -> namedConstraintType(tokens, before)
            AsnTypes.UPPER_REFERENCE, AsnTypes.NULL_KEYWORD, AsnTypes.RBRACE, AsnTypes.RPAREN -> {
                val type = typeEndingBefore(tokens, parenthesis)
                // "SEQUENCE (" can only be the constraint of a collection, a SEQUENCE needs its braces first.
                val collection = when (tokens[before]?.text) {
                    "SEQUENCE" -> AsnBuiltinType.SEQUENCE_OF
                    "SET" -> AsnBuiltinType.SET_OF
                    else -> null
                }
                if (collection != null) ScannedType(collection, null) else type
            }

            else -> null
        }
    }

    /** The type of the component whose name at distance [name] stands in a `WITH COMPONENTS` list. */
    private fun namedConstraintType(tokens: AsnPrecedingTokens, name: Int): ScannedType? {
        val separator = tokens.typeAt(name + 1)
        if (separator != AsnTypes.LBRACE && separator != AsnTypes.COMMA) return null
        val brace = enclosingOpener(tokens, name) ?: return null
        if (tokens.typeAt(brace) != AsnTypes.LBRACE || tokens.typeAt(brace + 1) != AsnTypes.COMPONENTS_KEYWORD) {
            return null
        }
        val owner = enclosingParenthesis(tokens, brace)?.let { constraintType(tokens, it) } ?: return null
        return memberType(tokens, owner, tokens[name]?.text ?: return null)
    }

    private fun resolve(tokens: AsnPrecedingTokens, base: ScannedType?, path: List<String?>): AsnExpectedType? {
        var type = base ?: return null
        for (name in path.asReversed()) {
            type = (if (name == null) type.element else memberType(tokens, type, name)) ?: return null
        }
        return expectedType(tokens, type)
    }

    private fun expectedType(tokens: AsnPrecedingTokens, type: ScannedType): AsnExpectedType = AsnExpectedType(
        type.builtinType,
        entries(tokens, type).mapNotNull { tokens[it]?.text }.toList(),
        type.elementName,
        type.element?.let { expectedType(tokens, it) },
    )

    /** The type notation whose last token is the one in front of [anchor]. */
    private fun typeEndingBefore(tokens: AsnPrecedingTokens, anchor: Int): ScannedType? {
        return typeStartingAt(tokens, (behindTypeEndingBefore(tokens, anchor) ?: return null) - 1)
    }

    /**
     * Whether the position directly follows the constraint behind the type of a `SEQUENCE`/`SET` component. Needed
     * by the completion, whose tree is broken there.
     */
    fun isBehindConstrainedComponent(tokens: AsnPrecedingTokens): Boolean {
        if (tokens.typeAt(1) != AsnTypes.RPAREN) return false
        val name = behindTypeEndingBefore(tokens, 0) ?: return false
        if (tokens.typeAt(name) != AsnTypes.IDENTIFIER) return false
        val separator = tokens.typeAt(name + 1)
        if (separator != AsnTypes.LBRACE && separator != AsnTypes.COMMA) return false
        val brace = enclosingBrace(tokens, name) ?: return false
        val owner = tokens[brace + 1]?.text
        return owner == "SEQUENCE" || owner == "SET"
    }

    /** The distance of the token in front of the type notation that ends directly in front of [anchor]. */
    private fun behindTypeEndingBefore(tokens: AsnPrecedingTokens, anchor: Int): Int? {
        var distance = anchor + 1
        // The constraints behind the type.
        while (tokens.typeAt(distance) == AsnTypes.RPAREN) {
            distance = (enclosingOpener(tokens, distance) ?: return null) + 1
        }
        if (tokens.typeAt(distance) == AsnTypes.RBRACE) {
            distance = (enclosingBrace(tokens, distance) ?: return null) + 1
        }
        while (true) {
            val tagOpener = tagOpenerOf(tokens, distance)
            if (isPartOfTypePhrase(tokens, distance)) {
                distance++
            } else if (tagOpener != null) {
                // A tag in front of the type, "x [0] IMPLICIT INTEGER".
                distance = tagOpener + 1
            } else if (tokens.typeAt(distance) == AsnTypes.RPAREN && tokens.typeAt(distance - 1) == AsnTypes.OF_KEYWORD) {
                // The constraint of a collection in front of OF.
                distance = (enclosingOpener(tokens, distance) ?: return null) + 1
                if (tokens.typeAt(distance) == AsnTypes.SIZE_KEYWORD) distance++
            } else {
                break
            }
        }
        return distance
    }

    /**
     * The distance of the `[` of the tag that ends at distance [end] with its `]` or with the `IMPLICIT`/`EXPLICIT`
     * behind it, `null` if no tag ends there.
     */
    private fun tagOpenerOf(tokens: AsnPrecedingTokens, end: Int): Int? {
        var distance = end
        if (tokens.typeAt(distance) in TAG_MODES) distance++
        if (tokens.typeAt(distance) != AsnTypes.RBRACKET) return null
        distance++
        while (tokens.typeAt(distance) in TAG_CONTENT) distance++
        return distance.takeIf { tokens.typeAt(it) == AsnTypes.LBRACKET }
    }

    /** The distance behind the tags that start at distance [start], read towards the position. */
    private fun behindTags(tokens: AsnPrecedingTokens, start: Int): Int {
        var distance = start
        while (tokens.typeAt(distance) == AsnTypes.LBRACKET) {
            distance--
            while (tokens.typeAt(distance) in TAG_CONTENT) distance--
            if (tokens.typeAt(distance) != AsnTypes.RBRACKET) return distance
            distance--
            if (tokens.typeAt(distance) in TAG_MODES) distance--
        }
        return distance
    }

    private fun isPartOfTypePhrase(tokens: AsnPrecedingTokens, distance: Int): Boolean {
        val type = tokens.typeAt(distance)
        return type in TYPE_WORDS || type == AsnTypes.OF_KEYWORD ||
                // The name of a list element type, "SET OF port INTEGER"
                (type == AsnTypes.IDENTIFIER && tokens.typeAt(distance + 1) == AsnTypes.OF_KEYWORD)
    }

    /** The type notation that starts at distance [start], read towards the position; its tags are skipped. */
    private fun typeStartingAt(tokens: AsnPrecedingTokens, start: Int): ScannedType? {
        var distance = behindTags(tokens, start)
        val words = ArrayList<String>()
        while (tokens.typeAt(distance) in TYPE_WORDS) {
            words.add(tokens[distance]?.text ?: break)
            distance--
        }
        if (words.isEmpty()) return null
        if (words.last() == "SEQUENCE" || words.last() == "SET") {
            if (tokens.typeAt(distance) == AsnTypes.SIZE_KEYWORD) distance--
            if (tokens.typeAt(distance) == AsnTypes.LPAREN) distance = behindParentheses(tokens, distance)
        }
        if (tokens.typeAt(distance) != AsnTypes.OF_KEYWORD) {
            val list = distance.takeIf { tokens.typeAt(it) == AsnTypes.LBRACE }
            return ScannedType(AsnBuiltinType.ofPhrase(words.joinToString(" ")), list)
        }
        words.add(tokens[distance]?.text ?: return null)
        distance--
        var elementName: String? = null
        if (tokens.typeAt(distance) == AsnTypes.IDENTIFIER) {
            elementName = tokens[distance]?.text
            distance--
        }
        return ScannedType(
            AsnBuiltinType.ofPhrase(words.joinToString(" ")),
            null,
            elementName,
            typeStartingAt(tokens, distance),
        )
    }

    /** The distance behind the `)` matching the `(` at distance [open], read towards the position. */
    private fun behindParentheses(tokens: AsnPrecedingTokens, open: Int): Int {
        var depth = 0
        var distance = open
        while (distance >= 1) {
            when (tokens.typeAt(distance)) {
                AsnTypes.LPAREN -> depth++
                AsnTypes.RPAREN -> depth--
            }
            distance--
            if (depth == 0) break
        }
        return distance
    }

    /** The type of the component, alternative or named list element [name] of [owner]. */
    private fun memberType(tokens: AsnPrecedingTokens, owner: ScannedType, name: String): ScannedType? {
        if (owner.builtinType?.isCollection == true) return owner.element?.takeIf { owner.elementName == name }
        if (owner.builtinType !in COMPONENT_OWNERS) return null
        val nameDistance = entries(tokens, owner).firstOrNull { tokens[it]?.text == name } ?: return null
        return typeStartingAt(tokens, nameDistance - 1)
    }

    /** The distances of the names that start an entry of the braces of [type]. */
    private fun entries(tokens: AsnPrecedingTokens, type: ScannedType): Sequence<Int> = sequence {
        var distance = (type.list ?: return@sequence) - 1
        var depth = 0
        var atEntryStart = true
        while (distance >= 1) {
            when (val tokenType = tokens.typeAt(distance)) {
                // The "," of a constraint in parentheses does not separate entries.
                AsnTypes.LBRACE, AsnTypes.LPAREN -> depth++
                AsnTypes.RPAREN -> if (depth > 0) depth--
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
