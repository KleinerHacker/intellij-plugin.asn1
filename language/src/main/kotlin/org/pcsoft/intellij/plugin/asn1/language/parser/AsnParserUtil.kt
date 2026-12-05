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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * `parserUtilClass` of `AsnGrammar.bnf`: extends [GeneratedParserUtilBase] (inheriting every standard helper the
 * generated [AsnParser] relies on, e.g. `consumeToken`, `recursion_guard_`) and adds the one semantic predicate
 * this grammar's declarative rules cannot express themselves - a GrammarKit guard (`&rule`) only ever looks at
 * token *types*, never their text.
 */
object AsnParserUtil : GeneratedParserUtilBase() {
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
     * For a non-empty `{ }`, `ObjIdComponentsList` never contains a comma, so a comma anywhere at the outer
     * brace level is an unambiguous signal that this is a named value list instead - found by a bounded forward
     * scan that tracks brace depth. A single entry with no comma stays ambiguous when its own value is itself a
     * bare NUMBER (indistinguishable from two bare ObjIdComponents) and is left as `OBJECT IDENTIFIER`, the same
     * behavior as before this predicate existed. Every other kind of first value is unambiguous even for a
     * single entry: a string, `TRUE`/`FALSE`/`NULL`, a bit/octet string literal, a negative number or a nested
     * `{` can never be an ObjIdComponent at all; a bare IDENTIFIER immediately followed by `:` is a nested
     * `choiceValue` (`name1 name2: value`), which ObjIdComponents can never contain either (nameAndNumberForm
     * needs `(`, not `:`, after its name) - only a bare IDENTIFIER NOT followed by `:` stays genuinely ambiguous,
     * since that alone is indistinguishable from a second bare ObjIdComponent.
     */
    @JvmStatic
    fun isNamedValueListStart(builder: PsiBuilder, level: Int): Boolean {
        if (builder.tokenType != AsnTypes.LBRACE) return false
        if (builder.lookAhead(1) == AsnTypes.RBRACE) return true
        if (builder.lookAhead(1) != AsnTypes.IDENTIFIER) return false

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
        AsnTypes.BINARY_START, AsnTypes.LBRACE,
    )

    private const val MAX_NAMED_VALUE_LIST_LOOKAHEAD = 500
}
