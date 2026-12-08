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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.PluginBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage

/**
 * Type of a single lexer token of the ASN.1 language. The constants are generated into [AsnTypes].
 */
class AsnTokenType(debugName: String) : IElementType(debugName, AsnLanguage) {
    /**
     * The name of the token as parser errors show it: a keyword or symbol as written (the parser quotes symbols
     * itself, e.g. `'<' expected`), a token without a fixed text is described.
     */
    override fun toString(): String {
        val name = super.toString()
        return when (name) {
            "STRING_START", "STRING_END" -> "\""
            "STRING_ESCAPE" -> "\"\""
            else -> DESCRIPTION_KEYS[name]?.let { PluginBundle.message(it) } ?: name
        }
    }

    private companion object {
        // The generated debug name of a token without a fixed text is its constant name. "<" is described too: the
        // parser would take it for the start of a rule name and leave it unquoted.
        val DESCRIPTION_KEYS: Map<String, String> = mapOf(
            "<" to "parser.token.less",
            "NUMBER" to "parser.token.number",
            "REAL_NUMBER" to "parser.token.real-number",
            "IDENTIFIER" to "parser.token.identifier",
            "UPPER_REFERENCE" to "parser.token.type-reference",
            "STRING_TEXT" to "parser.token.string-text",
            "BINARY_START" to "parser.token.quote",
            "BINARY_TEXT" to "parser.token.binary-text",
            "BINARY_END" to "parser.token.quote",
            "OTHER_SYMBOL" to "parser.token.symbol",
            "LINE_COMMENT" to "parser.token.comment",
            "BLOCK_COMMENT" to "parser.token.comment",
            "BAD_CHARACTER" to "parser.token.character",
        )
    }
}
