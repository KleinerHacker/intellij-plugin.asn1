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

import com.intellij.lexer.DelegateLexer
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * The lexer of the editor highlighting: [AsnLexerAdapter], which additionally reports a documentation comment as
 * [DOC_COMMENT] (see [AsnDocCommentSupport.isDocComment]). X.680 knows no such comment (clause 12.6), so for the
 * parser it stays an ordinary block comment.
 */
class AsnHighlightingLexer : DelegateLexer(AsnLexerAdapter()) {
    /** The token type of the delegate, [DOC_COMMENT] instead of a block comment which documents. */
    override fun getTokenType(): IElementType? {
        val type = super.getTokenType()
        val documents = type == AsnTypes.BLOCK_COMMENT &&
                AsnDocCommentSupport.isDocComment(bufferSequence.subSequence(tokenStart, tokenEnd))
        return if (documents) DOC_COMMENT else type
    }

    /** The token types only the highlighting knows. */
    companion object {
        /** A documentation comment. */
        @JvmField
        val DOC_COMMENT: IElementType = IElementType("ASN1_DOC_COMMENT", AsnLanguage)
    }
}
