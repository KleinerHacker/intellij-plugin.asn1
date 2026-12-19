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
import com.intellij.lang.parser.GeneratedParserUtilBase
import com.intellij.openapi.util.Key
import com.intellij.psi.TokenType
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * `parserUtilClass` of `AsnGrammar.bnf`: extends [GeneratedParserUtilBase] (inheriting every standard helper the
 * generated [AsnParser] relies on, e.g. `consumeToken`, `recursion_guard_`) and adds the semantic predicates and
 * external list separator rules this grammar's declarative rules cannot express themselves - a GrammarKit guard
 * (`&rule`) only ever looks at token *types*, never their text, and a plain `COMMA` token reference can only
 * accept or reject a comma, never tolerate a missing one or flag a superfluous one on its own.
 */
object AsnParserUtil : GeneratedParserUtilBase() {
    /**
     * Whether the current token starts `SEQUENCE OF` or `SET OF` (X.680 clauses 25, 27), possibly with a constraint
     * of the collection in front of `OF` (clause 49.5). Used as a zero width guard in front of `typeNotation`'s
     * `collectionTypeNotation` branch. `SIZE` behind `SEQUENCE`/`SET` only exists in this form, so it decides on its
     * own, which reports a missing `OF`.
     */
    @JvmStatic
    fun isCollectionKeyword(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenText !in COLLECTION_KEYWORDS) return false
        return when (builder.lookAhead(1)) {
            AsnTypes.OF_KEYWORD, AsnTypes.SIZE_KEYWORD -> true
            AsnTypes.LPAREN -> isOfBehindParentheses(builder)
            else -> false
        }
    }

    private fun isOfBehindParentheses(builder: PsiBuilder): Boolean {
        var depth = 0
        var step = 1
        while (step <= MAX_LOOKAHEAD) {
            when (builder.lookAhead(step)) {
                null, AsnTypes.ASSIGN, AsnTypes.BEGIN, AsnTypes.END -> return false
                AsnTypes.LPAREN -> depth++
                AsnTypes.RPAREN -> {
                    depth--
                    if (depth == 0) return builder.lookAhead(step + 1) == AsnTypes.OF_KEYWORD
                }
            }
            step++
        }
        return false
    }

    private val COLLECTION_KEYWORDS = setOf("SEQUENCE", "SET")

    /**
     * Whether the name and type just parsed belong to a value assignment: `::=` follows, or it is evidently missing,
     * because the module ends here or a value or the next assignment follows. A `,` or `}` for example shows that
     * they are something else, such as a stray component.
     */
    @JvmStatic
    fun isBehindValueAssignmentType(builder: PsiBuilder, level: Int): Boolean {
        val type = builder.tokenType
        return type == null || type in TOKENS_BEHIND_ASSIGNMENT_TYPE
    }

    private val TOKENS_BEHIND_ASSIGNMENT_TYPE = setOf(
        AsnTypes.ASSIGN, AsnTypes.END, AsnTypes.IDENTIFIER, AsnTypes.NUMBER, AsnTypes.REAL_NUMBER, AsnTypes.MINUS,
        AsnTypes.STRING_START, AsnTypes.BINARY_START, AsnTypes.TRUE, AsnTypes.FALSE,
    )

    /**
     * Parses the [type] of a type assignment (X.680 clause 16.1) and remembers that the builder is inside one, so
     * [isTypeWordAllowed] can end the type in front of the next assignment. The state is restored whatever the
     * result is, so it never leaks into the assignment behind.
     */
    @JvmStatic
    fun inTypeAssignment(builder: PsiBuilder, level: Int, type: Parser): Boolean {
        val outer = builder.getUserData(IN_TYPE_ASSIGNMENT)
        builder.putUserData(IN_TYPE_ASSIGNMENT, true)
        try {
            return type.parse(builder, level)
        } finally {
            builder.putUserData(IN_TYPE_ASSIGNMENT, outer)
        }
    }

    private val IN_TYPE_ASSIGNMENT = Key.create<Boolean>("asn.in.type.assignment")

    /**
     * Whether the current token may be a word of a type phrase. In a type assignment `Name ::=` is the start of the
     * next type assignment ("A ::= INTEGER B ::= A") and ends the type; everywhere else, e.g. in front of the `::=` of
     * a value assignment ("x OCTET STRING ::= ..."), every word belongs to the type. A zero width guard.
     */
    @JvmStatic
    fun isTypeWordAllowed(builder: PsiBuilder, level: Int): Boolean {
        if (builder.getUserData(IN_TYPE_ASSIGNMENT) != true) return true
        if (builder.tokenType != AsnTypes.UPPER_REFERENCE) return true
        return builder.lookAhead(1) != AsnTypes.ASSIGN && !startsValueAssignmentWithWrongName(builder)
    }

    /**
     * Whether the word [skip] tokens ahead (0 is the current one) starts a value assignment whose name is spelled with
     * an uppercase first letter (`Limit INTEGER ::= 5`): words follow up to a `::=`, behind which stands a value, not a
     * type. A word of a builtin type never is such a name.
     */
    private fun startsValueAssignmentWithWrongName(builder: PsiBuilder, skip: Int = 0): Boolean {
        val types = ArrayList<IElementType>()
        val texts = ArrayList<String>()
        var raw = 0
        while (types.size < MAX_NAME_LOOKAHEAD) {
            val type = builder.rawLookup(raw) ?: break
            if (type != TokenType.WHITE_SPACE && type != AsnTypes.LINE_COMMENT && type != AsnTypes.BLOCK_COMMENT) {
                types += type
                texts += builder.originalText.subSequence(builder.rawTokenTypeStart(raw), builder.rawTokenTypeStart(raw + 1)).toString()
            }
            raw++
        }
        return isNameOfValueAssignment({ types.getOrNull(it + skip) }, { texts.getOrElse(it + skip) { "" } }) {
            declaresTypeNamed(builder, it)
        }
    }

    private const val MAX_NAME_LOOKAHEAD = 64

    /**
     * Whether the word at index 0 is the name of a value assignment that is spelled with an uppercase first letter
     * (`Limit INTEGER ::= 5`), seen from the tokens [type] and [text] at an index (index 0 is the word itself): words
     * follow up to a `::=`, behind which stands a value, not a type. The name is the last word that is no word of a
     * builtin type and has a type behind it, so in `T ::= Other Limit INTEGER ::= 5` the type of `T` is `Other`. A
     * lowercase word behind the `::=` that [isDeclaredType] knows as the name of a type assignment is a type, not a
     * value: in `grade ::= Level Mark ::= grade` the word `Level` ends the type of `grade`.
     * Shared with the [AsnTypeIndex], which reads the same decision from its own tokens.
     */
    internal fun isNameOfValueAssignment(
        type: (Int) -> IElementType?,
        text: (Int) -> String,
        isDeclaredType: (String) -> Boolean,
    ): Boolean {
        if (type(0) != AsnTypes.UPPER_REFERENCE || text(0) in BUILTIN_TYPE_WORDS) return false
        var count = 1
        while (type(count).let { it == AsnTypes.UPPER_REFERENCE || it == AsnTypes.NULL_KEYWORD }) count++
        // A lowercase reference to a declared type may be the last word of the type: `V mark ::= 5`.
        if (type(count) == AsnTypes.IDENTIFIER && isDeclaredType(text(count))) count++
        if (count < 2 || type(count) != AsnTypes.ASSIGN) return false
        if ((1..count - 2).any { text(it) !in BUILTIN_TYPE_WORDS }) return false
        val behind = type(count + 1)
        if (behind == AsnTypes.UPPER_REFERENCE || behind == AsnTypes.LBRACKET) return false
        return !(behind == AsnTypes.IDENTIFIER && isDeclaredType(text(count + 1)))
    }

    /**
     * Zero width guard in front of the name of a type assignment: any word followed by `::=` is accepted; a word that
     * starts with a lowercase letter is turned into an `UPPER_REFERENCE`, so the tree is the same for every spelling and
     * the spelling is only checked by the annotator (skill `parser`).
     */
    @JvmStatic
    fun typeNameWord(builder: PsiBuilder, level: Int): Boolean {
        val type = builder.tokenType
        if (type == AsnTypes.UPPER_REFERENCE) return true
        if (type != AsnTypes.IDENTIFIER || builder.lookAhead(1) != AsnTypes.ASSIGN) {
            return expecting(builder, AsnTypes.UPPER_REFERENCE)
        }
        builder.remapCurrentToken(AsnTypes.UPPER_REFERENCE)
        return true
    }

    /**
     * Reports [type] as the token that was expected here (so the error message of the parser still names it) and answers
     * `false`; the token itself is never consumed, the guards only call this where the current token is another one.
     */
    private fun expecting(builder: PsiBuilder, type: IElementType): Boolean {
        GeneratedParserUtilBase.consumeToken(builder, type)
        return false
    }

    /**
     * Zero width guard in front of the name of a value assignment: a word followed by the start of a type is
     * accepted; one that starts with an uppercase letter is turned into an `IDENTIFIER`, see [typeNameWord].
     */
    @JvmStatic
    fun valueNameWord(builder: PsiBuilder, level: Int): Boolean = nameWord(builder) { startsTypeOrKnownAt(builder, 1) }

    /**
     * [valueNameWord] for the name of a component of a `SEQUENCE`, `SET` or `CHOICE`.
     */
    @JvmStatic
    fun componentNameWord(builder: PsiBuilder, level: Int): Boolean = nameWord(builder) { startsTypeOrKnownAt(builder, 1) }

    /**
     * [valueNameWord] for the name of an enumeration item, which `,`, `}` or `(` follows.
     */
    @JvmStatic
    fun itemNameWord(builder: PsiBuilder, level: Int): Boolean = nameWord(builder) {
        builder.lookAhead(1).let { it == AsnTypes.COMMA || it == AsnTypes.RBRACE || it == AsnTypes.LPAREN }
    }

    /**
     * [valueNameWord] for the name of a named bit, which `(` follows.
     */
    @JvmStatic
    fun bitNameWord(builder: PsiBuilder, level: Int): Boolean = nameWord(builder) { builder.lookAhead(1) == AsnTypes.LPAREN }

    /**
     * Zero width guard in front of the first word of a type: a word that starts with a lowercase letter is a reference
     * to a type if a type assignment of that spelling is declared in the text; it is turned into an `UPPER_REFERENCE`
     * then, see [typeNameWord].
     */
    @JvmStatic
    fun lowercaseTypeWord(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType != AsnTypes.IDENTIFIER || (startsTypeAt(builder, 1) && !nextDeclarationFollows(builder))) return false
        // In a type assignment "name ::=" is the next declaration, in a value assignment the "::=" follows the type.
        if (builder.getUserData(IN_TYPE_ASSIGNMENT) == true && builder.lookAhead(1) == AsnTypes.ASSIGN) return false
        if (!declaresTypeNamed(builder, builder.tokenText ?: return false)) return false
        builder.remapCurrentToken(AsnTypes.UPPER_REFERENCE)
        return true
    }

    /**
     * Zero width guard in front of `namedType` (`SEQUENCE OF port INTEGER`): refused for a word that is the name of a
     * declared type and has no type behind it, which is the element type itself (`SEQUENCE OF person`).
     */
    @JvmStatic
    fun isNamedType(builder: PsiBuilder, level: Int): Boolean =
        builder.tokenType != AsnTypes.IDENTIFIER || (startsTypeAt(builder, 1) && !nextDeclarationFollows(builder)) ||
            !declaresTypeNamed(builder, builder.tokenText ?: "")

    /**
     * Whether, inside a type assignment, the word behind the current one is the name of the next type assignment
     * (`Grade ::= level Mark ::= Level`) or of a value assignment with an uppercase name (`Grade ::= level V Mark ::= 5`):
     * then the current word ends the type, it is no name in front of a type. A word of a builtin type is never such a
     * name (`level INTEGER ::= 1` is a value assignment).
     */
    private fun nextDeclarationFollows(builder: PsiBuilder): Boolean =
        builder.getUserData(IN_TYPE_ASSIGNMENT) == true && builder.lookAhead(1) == AsnTypes.UPPER_REFERENCE &&
            ((builder.lookAhead(2) == AsnTypes.ASSIGN && wordAhead(builder, 1)?.second !in BUILTIN_TYPE_WORDS) ||
                startsValueAssignmentWithWrongName(builder, 1))

    private fun declaresTypeNamed(builder: PsiBuilder, name: String): Boolean {
        val index = builder.getUserData(DECLARED_TYPES)
            ?: AsnTypeIndex.of(builder.originalText).also { builder.putUserData(DECLARED_TYPES, it) }
        return index.declaresType(name)
    }

    private val DECLARED_TYPES = Key.create<AsnTypeIndex>("asn.declared.types")

    /**
     * Whether a type starts [step] tokens ahead: one of the words and brackets that start a type, or a lowercase word that
     * is the name of a declared type assignment.
     */
    private fun startsTypeOrKnownAt(builder: PsiBuilder, step: Int): Boolean {
        if (startsTypeAt(builder, step)) return true
        val (type, text) = wordAhead(builder, step) ?: return false
        return type == AsnTypes.IDENTIFIER && declaresTypeNamed(builder, text)
    }

    /**
     * The type and the text of the significant token [step] tokens ahead (0 is the current one), `null` behind the end.
     */
    private fun wordAhead(builder: PsiBuilder, step: Int): Pair<IElementType, String>? {
        var raw = 0
        var seen = 0
        while (true) {
            val type = builder.rawLookup(raw) ?: return null
            if (type != TokenType.WHITE_SPACE && type != AsnTypes.LINE_COMMENT && type != AsnTypes.BLOCK_COMMENT) {
                if (seen == step) {
                    return type to builder.originalText.subSequence(builder.rawTokenTypeStart(raw), builder.rawTokenTypeStart(raw + 1)).toString()
                }
                seen++
            }
            raw++
        }
    }

    private fun startsTypeAt(builder: PsiBuilder, step: Int): Boolean =
        builder.lookAhead(step).let { it == AsnTypes.UPPER_REFERENCE || it == AsnTypes.NULL_KEYWORD || it == AsnTypes.LBRACKET }

    /**
     * Accepts the current word as a name: an `IDENTIFIER` always, a word that starts with an uppercase letter only if
     * [followedBy] confirms that a name stands here; it becomes an `IDENTIFIER` then. A word of a builtin type is no name.
     */
    private inline fun nameWord(builder: PsiBuilder, followedBy: () -> Boolean): Boolean {
        val type = builder.tokenType
        if (type == AsnTypes.IDENTIFIER) return true
        if (type != AsnTypes.UPPER_REFERENCE || builder.tokenText in BUILTIN_TYPE_WORDS || !followedBy()) {
            return expecting(builder, AsnTypes.IDENTIFIER)
        }
        builder.remapCurrentToken(AsnTypes.IDENTIFIER)
        return true
    }

    /**
     * Whether the current token is a word of a builtin type phrase (e.g. `OBJECT`, `IDENTIFIER`, `UTF8String`), as
     * opposed to the name of a type assignment. A zero width guard in front of the word.
     */
    @JvmStatic
    fun isBuiltinTypeWord(builder: PsiBuilder, level: Int): Boolean = builder.tokenText in BUILTIN_TYPE_WORDS

    internal val BUILTIN_TYPE_WORDS: Set<String> by lazy {
        AsnBuiltinType.entries.flatMap { it.phrase.split(' ') }.toSet()
    }

    /**
     * Parses the `::=` of a value assignment and the [value] behind it. A missing `::=` is reported on its own and
     * nothing is consumed, so what follows, e.g. the next assignment, is not taken for the value.
     */
    @JvmStatic
    fun assignedValue(builder: PsiBuilder, level: Int, value: Parser): Boolean {
        if (builder.tokenType != AsnTypes.ASSIGN) {
            builder.error(AsnBundle.message("parser.assignment.expected"))
            return true
        }
        builder.advanceLexer()
        if (isValueAssignmentStartAhead(builder)) return true
        return value.parse(builder, level)
    }

    /**
     * Whether the current token is the name of the next value assignment whose type starts with a word of a builtin
     * type (`name INTEGER ::=`). It is no value then: a value assignment whose own value is missing (e.g. just
     * deleted) must not swallow the name of the next assignment as its value, which would leave the rest of that
     * assignment misread. A type named by an own type assignment is not checked, as `value Name ::=` cannot be told
     * from a value in front of the type assignment `Name ::=`.
     */
    private fun isValueAssignmentStartAhead(builder: PsiBuilder): Boolean {
        if (builder.tokenType != AsnTypes.IDENTIFIER) return false
        val first = builder.lookAhead(1)
        val builtin = first == AsnTypes.NULL_KEYWORD ||
            (first == AsnTypes.UPPER_REFERENCE && wordAhead(builder, 1)?.second in BUILTIN_TYPE_WORDS)
        if (!builtin) return false
        for (step in 2..8) {
            when (builder.lookAhead(step)) {
                AsnTypes.ASSIGN -> return true
                AsnTypes.LBRACE, AsnTypes.RBRACE, AsnTypes.COMMA, AsnTypes.END, null -> return false
            }
        }
        return false
    }

    /**
     * Consumes the `)` that closes a constraint. Anything unexpected in front of it is skipped as one error up to the
     * matching `)`. If there is none, the skipping ends in front of whatever ends the surrounding construct, so an
     * unfinished constraint does not swallow the rest of the file. Where something else is missing in front of the
     * `)` already, e.g. the upper end in `(1..`, only that is reported. Always returns `true`.
     */
    @JvmStatic
    fun closeConstraint(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType == AsnTypes.RPAREN) {
            builder.advanceLexer()
            return true
        }
        val hasClosingParenthesis = hasClosingParenthesisAhead(builder)
        val marker = builder.mark()
        var parentheses = 0
        var braces = 0
        var closed = false
        var skipped = false
        while (!closed && !builder.eof()) {
            val type = builder.tokenType
            if (type in CONSTRAINT_HARD_STOPS) break
            if (!hasClosingParenthesis && parentheses == 0 && braces == 0 && type in CONSTRAINT_LIST_STOPS) break
            when (type) {
                AsnTypes.LPAREN -> parentheses++
                AsnTypes.LBRACE -> braces++
                AsnTypes.RBRACE -> braces--
                AsnTypes.RPAREN -> if (parentheses == 0) closed = true else parentheses--
            }
            builder.advanceLexer()
            skipped = true
        }
        if (!skipped && AsnPrecedingTokens.of(builder).typeAt(1) in TOKENS_AWAITING_CONTENT) {
            marker.drop()
            return true
        }
        val key = if (closed) "parser.constraint.unexpected" else "parser.constraint.unclosed"
        marker.error(AsnBundle.message(key))
        return true
    }

    /** Whether the constraint the builder is in is closed later on, e.g. behind a superfluous "," as in `(1, 2)`. */
    private fun hasClosingParenthesisAhead(builder: PsiBuilder): Boolean {
        var parentheses = 0
        var braces = 0
        for (step in 0..MAX_LOOKAHEAD) {
            val type = builder.lookAhead(step) ?: return false
            if (type in CONSTRAINT_HARD_STOPS) return false
            when (type) {
                AsnTypes.LPAREN -> parentheses++
                AsnTypes.RPAREN -> if (parentheses-- == 0) return true
                AsnTypes.LBRACE -> braces++
                AsnTypes.RBRACE -> if (braces-- == 0) return false
            }
        }
        return false
    }

    // Behind each of these the parser requires something, whose absence it reports itself.
    private val TOKENS_AWAITING_CONTENT = setOf(
        AsnTypes.LPAREN, AsnTypes.RANGE, AsnTypes.LESS, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.COMMA,
        AsnTypes.COLON, AsnTypes.EXCLAMATION, AsnTypes.UNION_KEYWORD, AsnTypes.INTERSECTION_KEYWORD,
        AsnTypes.EXCEPT_KEYWORD, AsnTypes.ALL_KEYWORD, AsnTypes.SIZE_KEYWORD, AsnTypes.FROM_KEYWORD,
        AsnTypes.PATTERN_KEYWORD, AsnTypes.SETTINGS_KEYWORD, AsnTypes.INCLUDES_KEYWORD, AsnTypes.WITH_KEYWORD,
        AsnTypes.COMPONENT_KEYWORD, AsnTypes.COMPONENTS_KEYWORD, AsnTypes.CONTAINING_KEYWORD,
        AsnTypes.ENCODED_KEYWORD, AsnTypes.BY_KEYWORD, AsnTypes.CONSTRAINED_KEYWORD,
    )

    private val CONSTRAINT_HARD_STOPS = setOf(AsnTypes.ASSIGN, AsnTypes.BEGIN, AsnTypes.END, AsnTypes.DEFINITIONS)

    private val CONSTRAINT_LIST_STOPS =
        setOf(AsnTypes.COMMA, AsnTypes.RBRACE, AsnTypes.OPTIONAL_KEYWORD, AsnTypes.DEFAULT_KEYWORD)

    private const val MAX_LOOKAHEAD = 500

    /**
     * Whether the current `{` opens the value of a `SEQUENCE OF`/`SET OF`. Its braces can look like every other braced
     * value (`{ a, b }` like named bits, `{ 80 }` like an `OBJECT IDENTIFIER`), so only the declared type decides
     * ([AsnExpectedTypeScanner]).
     */
    @JvmStatic
    fun isValueListStart(builder: PsiBuilder, level: Int): Boolean =
        builder.tokenType == AsnTypes.LBRACE && expectedBuiltinType(builder)?.isCollection == true

    private fun expectedBuiltinType(builder: PsiBuilder): AsnBuiltinType? =
        AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(builder))?.builtinType

    /**
     * Whether the current token is the literal word `ENUMERATED` (X.680 clause 20). Used as a zero width guard
     * (`&<<isEnumeratedKeyword>>`) in front of `typeNotation`'s `enumeratedTypeNotation` branch, so it never
     * consumes anything itself: a `false` result leaves the builder exactly where it found it.
     *
     * `ENUMERATED { ... }` and `BIT STRING`'s `NamedBitList` (`{ identifier(value)?, ... }`) share the exact same
     * brace syntax once every item happens to carry an explicit value (e.g. `{ a(0), b(1) }`), so no amount of
     * lookahead on token types alone can tell the two apart in that case. Only the type's own leading word can,
     * since `ENUMERATED` is always written standalone, never combined with another word the way e.g.
     * `BIT STRING` is.
     */
    @JvmStatic
    fun isEnumeratedKeyword(builder: PsiBuilder, level: Int): Boolean = builder.tokenText == "ENUMERATED"

    /**
     * Whether the current token is the literal word `SEQUENCE`, `SET` or `CHOICE` (X.680 clauses 25, 26, 29).
     * Used as a zero width guard (`&<<isStructuredKeyword>>`) in front of `typeNotation`'s `structuredTypeNotation`
     * branch, for the same reason [isEnumeratedKeyword] guards `enumeratedTypeNotation`: a `componentTypeList`
     * shares brace syntax with `namedBitList`/`enumerationItemList` that token types alone cannot always tell
     * apart, so the type's own leading word decides instead.
     */
    @JvmStatic
    fun isStructuredKeyword(builder: PsiBuilder, level: Int): Boolean = builder.tokenText in STRUCTURED_KEYWORDS

    private val STRUCTURED_KEYWORDS = setOf("SEQUENCE", "SET", "CHOICE")

    /**
     * Whether the current `{` opens a SEQUENCE/SET value's named value list (`{ name1 value1, name2 value2 }`,
     * X.680 clauses 25.8/26.6) rather than an `OBJECT IDENTIFIER` value (`{ iso(1) 3 6 }`, clause 32), which
     * shares the exact same brace syntax. Used as a zero width guard (`&<<isNamedValueListStart>>`) in front of
     * `valueNotation`'s `namedValueList` branch.
     *
     * A genuinely empty `{ }` is always chosen as an empty named value list, never as `OBJECT IDENTIFIER`:
     * clause 32.3's `ObjIdComponentsList` requires at least one `ObjIdComponents`, so `{ }` can never be a real
     * object identifier value in the first place, leaving nothing to be ambiguous with. This also covers `BIT
     * STRING`'s own, syntactically identical `{ }` value (clause 22.9); which of the two the empty node actually
     * means is for the declared type to decide, checked once it is known - by [AsnAnnotator.checkValueMatchesType],
     * not here.
     *
     * For a non-empty `{ }`, the shape of the tokens decides where it can ([hasNamedValueListShape]). Where it
     * cannot (a single entry whose value is a bare number or name, e.g. `{ age 42 }`, looks like two
     * ObjIdComponents), the declared type in front of the value decides ([AsnExpectedTypeScanner]). If that type is
     * unknown too, the braces are left as `OBJECT IDENTIFIER`.
     */
    @JvmStatic
    fun isNamedValueListStart(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType != AsnTypes.LBRACE) return false
        if (builder.lookAhead(1) == AsnTypes.RBRACE) return true
        if (builder.lookAhead(1) != AsnTypes.IDENTIFIER) return false
        return hasNamedValueListShape(builder) || isSequenceOrSetExpected(builder)
    }

    private fun isSequenceOrSetExpected(builder: PsiBuilder): Boolean {
        val type = expectedBuiltinType(builder)
        return type == AsnBuiltinType.SEQUENCE || type == AsnBuiltinType.SET
    }

    /**
     * Whether the braces can only be a named value list: `ObjIdComponentsList` never contains a comma, so a comma
     * at the outer brace level is unambiguous, found by a bounded forward scan that tracks brace depth. So is a
     * first value that can never be an ObjIdComponent: a string, `TRUE`/`FALSE`/`NULL`, a bit/octet string literal,
     * a negative number, a nested `{` or a `choiceValue` (`name1 name2: value`).
     */
    private fun hasNamedValueListShape(builder: PsiBuilder): Boolean {
        var depth = 1
        var step = 2
        while (step <= MAX_NAMED_VALUE_LIST_LOOKAHEAD) {
            when (builder.lookAhead(step)) {
                null -> break
                AsnTypes.LBRACE -> depth++
                AsnTypes.RBRACE -> {
                    depth--
                    if (depth == 0) break
                }

                AsnTypes.COMMA -> if (depth == 1) return true
                AsnTypes.DEFINITIONS, AsnTypes.ASSIGN, AsnTypes.BEGIN, AsnTypes.END -> break
                else -> Unit
            }
            step++
        }
        return when (builder.lookAhead(2)) {
            in UNAMBIGUOUS_NAMED_VALUE_START_TOKENS -> true
            AsnTypes.IDENTIFIER -> builder.lookAhead(3) == AsnTypes.COLON
            else -> false
        }
    }

    private val UNAMBIGUOUS_NAMED_VALUE_START_TOKENS = setOf(
        AsnTypes.MINUS, AsnTypes.STRING_START, AsnTypes.TRUE, AsnTypes.FALSE, AsnTypes.NULL_KEYWORD,
        AsnTypes.BINARY_START, AsnTypes.LBRACE, AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY,
        AsnTypes.NOT_A_NUMBER,
    )

    private const val MAX_NAMED_VALUE_LIST_LOOKAHEAD = 500

    /**
     * The separator between two entries of a comma separated list inside braces (`componentTypeList`,
     * `namedValueList`, `namedBitList`, `enumerationItemList`, `namedBitValueList`): every entry of each of
     * these lists starts with `IDENTIFIER`, so a missing `,` directly in front of one is unambiguous. Used as
     * an external rule (`<<listSeparator>>`) in place of a literal `COMMA` token reference in each list's
     * `(COMMA entry)*` tail; an external rule's token consumption is exactly as reversible by the surrounding
     * `*` loop's own backtracking as a literal token match would be, so this changes nothing for well formed
     * input.
     *
     * If no `,` is there but an `IDENTIFIER` is, a local, zero width error is reported instead of silently
     * ending the list right there (the previous behavior of a plain `COMMA` reference): without this, a missing
     * `,` makes the `*` loop stop, leaving the next entry - and everything textually behind it - to be
     * re-parsed as unrelated top level content by whichever rule happens to run next, scattering the rest of
     * the file into single token junk instead of one local diagnostic. If neither a `,` nor an `IDENTIFIER`
     * follows (e.g. the list is genuinely done, next is `}`), this returns `false` exactly like a plain `COMMA`
     * reference would, so the loop ends the same way it always did and the owning rule's own `pin`/
     * `recoverWhile` still handles every other kind of malformed input unchanged.
     *
     * Once the first `,` (or its zero width substitute for a missing one) is accounted for, every directly
     * following `,` is a superfluous repetition of the same separator (e.g. `a, , b`): each one is consumed
     * and reported in its own right, so a run of several stray commas is fully consumed, with every one of
     * them getting its own diagnostic instead of only the first.
     *
     * This only ever runs once `valueNotation` has already committed to the owning list rule; for
     * `namedBitValueList`, that decision (`namedBitValueListGuard`) itself still requires a `,` right behind
     * the very first entry to tell it apart from an `OBJECT IDENTIFIER` value's bare name form, so a
     * completely comma-less `namedBitValueList` never reaches this rule at all and stays ambiguous with
     * `OBJECT IDENTIFIER`, same as before this change - only a missing `,` *after* at least one real `,` has
     * already been seen is covered there.
     */
    @JvmStatic
    fun listSeparator(builder: PsiBuilder, level: Int): Boolean = separator(builder) { it == AsnTypes.IDENTIFIER }

    /**
     * [listSeparator] for a `valueList`, whose elements are values of any kind, so a missing `,` is recognised in
     * front of every token that can start a value.
     */
    @JvmStatic
    fun valueSeparator(builder: PsiBuilder, level: Int): Boolean =
        !isNameBeforeBuiltinType(builder, level) && separator(builder) { it in VALUE_START_TOKENS }

    /**
     * Whether the current token is an `IDENTIFIER` directly followed by a word of a builtin type (`name INTEGER`). No
     * value is ever written like that, so it is the name of the next assignment: an unclosed value list ends in front
     * of it instead of swallowing the rest of the module. A zero width guard (`!<<isNameBeforeBuiltinType>>`).
     */
    @JvmStatic
    fun isNameBeforeBuiltinType(builder: PsiBuilder, level: Int): Boolean =
        builder.tokenType == AsnTypes.IDENTIFIER && builder.lookAhead(1) == AsnTypes.UPPER_REFERENCE &&
            wordAhead(builder, 1)?.second in BUILTIN_TYPE_WORDS

    /**
     * [listSeparator] for the lists of named values and of named bits of a value (`namedValueList`,
     * `namedBitValueList`): no value is ever written as a name directly followed by a builtin type, so such a name is
     * the one of the next assignment and ends the list instead of being taken as one more entry.
     */
    @JvmStatic
    fun valueNameSeparator(builder: PsiBuilder, level: Int): Boolean =
        !isNameBeforeBuiltinType(builder, level) && listSeparator(builder, level)

    private val VALUE_START_TOKENS = setOf(
        AsnTypes.IDENTIFIER, AsnTypes.NUMBER, AsnTypes.REAL_NUMBER, AsnTypes.MINUS, AsnTypes.STRING_START,
        AsnTypes.BINARY_START, AsnTypes.TRUE, AsnTypes.FALSE, AsnTypes.NULL_KEYWORD, AsnTypes.LBRACE,
        AsnTypes.PLUS_INFINITY, AsnTypes.MINUS_INFINITY, AsnTypes.NOT_A_NUMBER,
    )

    private fun separator(builder: PsiBuilder, startsEntry: (IElementType?) -> Boolean): Boolean {
        if (builder.tokenType == AsnTypes.COMMA) {
            builder.advanceLexer()
        } else if (startsEntry(builder.tokenType)) {
            builder.error(AsnBundle.message("parser.list.separator-missing"))
        } else {
            return false
        }
        while (builder.tokenType == AsnTypes.COMMA) {
            val marker = builder.mark()
            builder.advanceLexer()
            marker.error(AsnBundle.message("parser.list.separator-extra"))
        }
        return true
    }

    /**
     * Every `,` directly in front of the closing `}` of the same five lists [listSeparator] applies to: none of
     * them allows a trailing separator (each is a plain comma separated list, with no optional trailing `,` of
     * its own in the grammar), so every one found here is consumed and reported, the same way [listSeparator]
     * reports every stray `,` beyond the first between two entries. Used as an external rule
     * (`<<noTrailingComma>>`) right before the `RBRACE` of each of the five rules. Always returns `true`,
     * including when there is no `,` at all (the common case): it runs unconditionally as part of the owning
     * rule's already pinned top level sequence, not inside a `*`/`?` sub-rule of its own, so it must never
     * itself fail.
     */
    @JvmStatic
    fun noTrailingComma(builder: PsiBuilder, level: Int): Boolean {
        while (builder.tokenType == AsnTypes.COMMA) {
            val marker = builder.mark()
            builder.advanceLexer()
            marker.error(AsnBundle.message("parser.list.separator-extra"))
        }
        return true
    }

    /**
     * Whether the current token starts an information object class assignment (X.681 clause 9): a name, `::=` and the
     * keyword `CLASS`. Used as a zero width guard (`&<<isClassAssignmentStart>>`) in front of `classAssignment`, so it
     * never consumes anything. The spelling of the name is irrelevant here, see [typeNameWord].
     */
    @JvmStatic
    fun isClassAssignmentStart(builder: PsiBuilder, level: Int): Boolean {
        val type = builder.tokenType
        if (type != AsnTypes.UPPER_REFERENCE && type != AsnTypes.IDENTIFIER) return false
        return builder.lookAhead(1) == AsnTypes.ASSIGN && builder.lookAhead(2) == AsnTypes.CLASS_KEYWORD
    }

    /**
     * The separator between two fields of a `classFieldList`, tolerant like [listSeparator]: a missing `,` in front of
     * the start of another field (`&`, or a word, since a field may be written without its ampersand) is reported
     * locally and every superfluous `,` is consumed and reported.
     */
    @JvmStatic
    fun classFieldSeparator(builder: PsiBuilder, level: Int): Boolean =
        separator(builder) { it == AsnTypes.AMPERSAND || it == AsnTypes.IDENTIFIER || it == AsnTypes.UPPER_REFERENCE }

    /**
     * Whether the current token starts an information object assignment (X.681 clause 11): a name, the name of a
     * declared class, `::=` and `{`. Used as a zero width guard (`&<<isObjectAssignmentStart>>`) in front of
     * `objectAssignment`, so it never consumes anything. Any other word in front of `::= {` stays a value assignment.
     */
    @JvmStatic
    fun isObjectAssignmentStart(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType != AsnTypes.IDENTIFIER || builder.lookAhead(1) != AsnTypes.UPPER_REFERENCE) return false
        if (builder.lookAhead(2) != AsnTypes.ASSIGN || builder.lookAhead(3) != AsnTypes.LBRACE) return false
        val name = wordAhead(builder, 1)?.second ?: return false
        val index = builder.getUserData(DECLARED_TYPES)
            ?: AsnTypeIndex.of(builder.originalText).also { builder.putUserData(DECLARED_TYPES, it) }
        return index.declaresClass(name)
    }

    /**
     * Whether the current token starts an information object set assignment (X.681 clause 12): a name that starts with
     * an uppercase letter, the name of a declared class, `::=` and `{`, e.g. `Operations OPERATION ::= { read | write }`.
     * Used as a zero width guard (`&<<isObjectSetAssignmentStart>>`) in front of `objectSetAssignment`, behind the guard
     * of the object assignment: both are written the same way and only the first letter of the name tells them apart
     * (X.681 clauses 7.3 and 7.4), so this is the one place where the grammar looks at the spelling of a name.
     */
    @JvmStatic
    fun isObjectSetAssignmentStart(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType != AsnTypes.UPPER_REFERENCE || builder.lookAhead(1) != AsnTypes.UPPER_REFERENCE) return false
        if (builder.lookAhead(2) != AsnTypes.ASSIGN || builder.lookAhead(3) != AsnTypes.LBRACE) return false
        val name = wordAhead(builder, 1)?.second ?: return false
        val index = builder.getUserData(DECLARED_TYPES)
            ?: AsnTypeIndex.of(builder.originalText).also { builder.putUserData(DECLARED_TYPES, it) }
        return index.declaresClass(name)
    }

    /**
     * Whether the current token is the start of the next assignment (`name ::=` or `name Class ::=`). The body of an
     * object or of an object set ends in front of it, so a missing `}` does not swallow the rest of the module. A zero
     * width guard.
     */
    @JvmStatic
    fun isAssignmentAhead(builder: PsiBuilder, level: Int): Boolean {
        val type = builder.tokenType
        if (type != AsnTypes.IDENTIFIER && type != AsnTypes.UPPER_REFERENCE) return false
        if (builder.lookAhead(1) == AsnTypes.ASSIGN) return true
        return builder.lookAhead(1) == AsnTypes.UPPER_REFERENCE && builder.lookAhead(2) == AsnTypes.ASSIGN
    }
}
