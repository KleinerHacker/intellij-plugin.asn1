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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.codeInsight.editorActions.QuoteHandler
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.highlighter.HighlighterIterator
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Supports "Insert pair quote" (and, as a consequence, "Surround selection on typing quote") for `"` (a cstring,
 * X.680 clause 41) and `'` (a bit/octet string, X.680 clauses 22/23).
 *
 * Not a [com.intellij.codeInsight.editorActions.SimpleTokenSetQuoteHandler]: that base class assumes a single
 * token spans the whole literal, opening and closing delimiter included (e.g. Java's string literal token), but
 * the lexer reports the opening quote ([AsnTypes.STRING_START]/[AsnTypes.BINARY_START]), the content
 * ([AsnTypes.STRING_TEXT]/[AsnTypes.STRING_ESCAPE]/[AsnTypes.BINARY_TEXT]) and the closing quote
 * ([AsnTypes.STRING_END]/[AsnTypes.BINARY_END]) as separate tokens, so every check here is done directly against
 * these token types instead. A `'` closing quote may carry a `B`/`H` suffix (e.g. `'B`), so, unlike a plain
 * closing `"`, its quote character is always the *first* character of the token, not the last.
 */
class AsnQuoteHandler : QuoteHandler {
    /**
     * Whether [offset] is the start of an opening quote token, called right after that quote has been typed.
     */
    override fun isOpeningQuote(iterator: HighlighterIterator, offset: Int): Boolean =
        (iterator.tokenType == AsnTypes.STRING_START || iterator.tokenType == AsnTypes.BINARY_START) &&
                offset == iterator.start

    /**
     * Whether [offset] is the start of a closing quote token, called before a quote is typed, to decide whether
     * it is typed over an existing one (moving the caret) instead of being inserted.
     */
    override fun isClosingQuote(iterator: HighlighterIterator, offset: Int): Boolean =
        (iterator.tokenType == AsnTypes.STRING_END || iterator.tokenType == AsnTypes.BINARY_END) &&
                offset == iterator.start

    /**
     * Whether the literal just opened at [iterator] (an opening quote, see [isOpeningQuote]) has no matching
     * closing quote anywhere ahead of it on the same line, in which case the platform inserts the closing quote
     * automatically. [iterator] is left at its original position again once the scan is done.
     *
     * Scoped to the current line, not the rest of the document: the lexer has no notion of a value assignment's
     * own boundaries, so an unbounded scan would run straight through unrelated, later content and could find the
     * closing quote of a completely different, already complete string literal further down in the file,
     * mistaking it for this one's own terminator and wrongly skipping the auto-close.
     */
    override fun hasNonClosedLiteral(editor: Editor, iterator: HighlighterIterator, offset: Int): Boolean {
        val closingType = when (iterator.tokenType) {
            AsnTypes.STRING_START -> AsnTypes.STRING_END
            AsnTypes.BINARY_START -> AsnTypes.BINARY_END
            else -> return false
        }
        val start = iterator.start
        val document = editor.document
        val lineEnd = document.getLineEndOffset(document.getLineNumber(offset))
        try {
            iterator.advance()
            while (!iterator.atEnd() && iterator.start < lineEnd) {
                if (iterator.tokenType == closingType) return false
                iterator.advance()
            }
            return true
        } finally {
            while (iterator.atEnd() || iterator.start != start) iterator.retreat()
        }
    }

    /**
     * Whether [iterator] stands on any token belonging to a string or binary literal, opening/closing quote and
     * content alike.
     */
    override fun isInsideLiteral(iterator: HighlighterIterator): Boolean = when (iterator.tokenType) {
        AsnTypes.STRING_START, AsnTypes.STRING_TEXT, AsnTypes.STRING_ESCAPE, AsnTypes.STRING_END,
        AsnTypes.BINARY_START, AsnTypes.BINARY_TEXT, AsnTypes.BINARY_END -> true
        else -> false
    }
}
