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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.TokenType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * The text changes the tagging quickfixes and intentions share. Works on incomplete trees: a part that is missing
 * yields `null`, so the caller offers nothing.
 */
internal object AsnTagEditing {
    /**
     * Removes [element] together with the whitespace directly in front of it, so `[0] IMPLICIT INTEGER` becomes
     * `[0] INTEGER`. Works on the tree, so it also serves the preview of a quickfix.
     */
    fun removeWithLeadingWhitespace(element: PsiElement) {
        val node = element.node ?: return
        val parent = node.treeParent ?: return
        val previous = node.treePrev
        val start = if (previous != null && previous.elementType == TokenType.WHITE_SPACE) previous else node
        parent.removeRange(start, node.treeNext)
    }

    /**
     * The same as [removeWithLeadingWhitespace], but on [document].
     */
    fun removeWithLeadingWhitespace(document: Document, element: PsiElement) {
        val range = rangeWithLeadingWhitespace(element)
        document.deleteString(range.startOffset, range.endOffset)
    }

    /**
     * The range of [element] together with the whitespace directly in front of it, the text
     * [removeWithLeadingWhitespace] removes.
     */
    fun rangeWithLeadingWhitespace(element: PsiElement): TextRange {
        val previous = element.prevSibling
        val start = if (previous is PsiWhiteSpace) previous.textRange.startOffset else element.textRange.startOffset
        return TextRange(start, element.textRange.endOffset)
    }

    /**
     * The `tag` at [element]: [element] itself or the nearest `tag` around it.
     */
    fun tagAt(element: PsiElement): PsiElement? =
        PsiTreeUtil.findFirstParent(element, false) { it.node?.elementType == AsnTypes.TAG }

    /**
     * The `componentTypeList` at [element]: the nearest one around it, or the one of the type whose keyword
     * (`SEQUENCE`, `SET`, `CHOICE`) [element] is.
     */
    fun componentTypeListAt(element: PsiElement): PsiElement? {
        val parent = element.parent
        if (element.node?.elementType == AsnTypes.UPPER_REFERENCE && parent?.node?.elementType == AsnTypes.TYPE_NOTATION) {
            parent.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi?.let { return it }
        }
        return PsiTreeUtil.findFirstParent(element, false) { it.node?.elementType == AsnTypes.COMPONENT_TYPE_LIST }
    }

    /**
     * The range of all tags of [typeNotation] up to the start of the type behind them, e.g. `[0] IMPLICIT ` of
     * `[0] IMPLICIT INTEGER`; `null` if the type has no tag.
     */
    fun tagsRange(typeNotation: PsiElement): TextRange? {
        val tags = AsnTagSupport.tagsOf(typeNotation)
        val first = tags.firstOrNull() ?: return null
        var next = tags.last().nextSibling
        while (next is PsiWhiteSpace || next is PsiComment) next = next.nextSibling
        val end = next?.textRange?.startOffset ?: tags.last().textRange.endOffset
        return TextRange(first.textRange.startOffset, end)
    }

    /**
     * The start offset of the number of [tag] (its `-`, its literal or its value reference), `null` if it is missing.
     */
    fun numberStartOf(tag: PsiElement): Int? =
        (AsnTagSupport.minusOf(tag) ?: AsnTagSupport.numberTokenOf(tag) ?: AsnTagSupport.definedValueOf(tag))
            ?.textRange?.startOffset

    /**
     * The `[` of [tag], `null` if it is missing.
     */
    fun openingBracketOf(tag: PsiElement): PsiElement? = tag.node?.findChildByType(AsnTypes.LBRACKET)?.psi

    /**
     * The `]` of [tag], `null` if it is missing.
     */
    fun closingBracketOf(tag: PsiElement): PsiElement? = tag.node?.findChildByType(AsnTypes.RBRACKET)?.psi
}
