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
}
