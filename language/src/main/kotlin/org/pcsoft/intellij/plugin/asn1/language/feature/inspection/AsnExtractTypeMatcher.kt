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

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.SyntaxTraverser
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * How a place that writes the type to extract relates to it.
 */
internal enum class AsnExtractMatchKind {
    /**
     * The place writes exactly the same type, with the same tags and constraints (ITU-T X.680: a tag or a constraint
     * makes another type, so `INTEGER` and `INTEGER (1..9)` are not the same).
     */
    IDENTICAL,

    /**
     * The place writes the type and more: further tags in front of it and further constraints behind it, e.g.
     * `INTEGER (1..9)` for the type `INTEGER`. X.680 allows both behind a reference as well (clause 49), so only the
     * part that is the type can be replaced by its name, the tags and constraints around it stay.
     */
    COMPLETE,
}

/**
 * A place in the module that writes the type to extract.
 *
 * @property kind How the place relates to the type to extract.
 * @property range The text to replace by the name of the new type: the whole type for [AsnExtractMatchKind.IDENTICAL],
 * only the part that equals the type to extract for [AsnExtractMatchKind.COMPLETE].
 */
internal data class AsnExtractMatch(val kind: AsnExtractMatchKind, val range: TextRange)

/**
 * Finds the places of a module that write the same type as the one that is extracted ([AsnExtractTypeSupport]), like
 * the search for the same constant value when a constant is introduced. A type is compared as a whole, with its tags,
 * its words, its lists and its constraints, token by token: whitespace, comments and the layout of a list do not
 * matter, a different component name does. Works on incomplete trees: a place with an error in it never matches.
 */
internal object AsnExtractTypeMatcher {
    /**
     * One significant part of a type: a tag, a word, a list or a constraint.
     */
    private data class Part(val elementType: IElementType?, val text: String, val range: TextRange)

    /**
     * The places in the module of [source] that write the same type as [source], in the order of the text. [source]
     * itself and everything in it are not part of the result; a place inside of another match is not one either.
     * Empty if [source] is incomplete.
     */
    fun matchesOf(source: PsiElement): List<AsnExtractMatch> {
        val sourceParts = partsOf(source) ?: return emptyList()
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(source) ?: return emptyList()
        val result = mutableListOf<AsnExtractMatch>()
        var coveredUntil = -1
        val candidates = SyntaxTraverser.psiTraverser(moduleBody)
            .filter { it.node?.elementType == AsnTypes.TYPE_NOTATION }
            .toList()
        for (candidate in candidates) {
            if (candidate == source || PsiTreeUtil.isAncestor(source, candidate, true)) continue
            if (candidate.textRange.startOffset < coveredUntil) continue
            val match = matchOf(candidate, sourceParts) ?: continue
            result += match
            coveredUntil = candidate.textRange.endOffset
        }
        return result
    }

    private fun matchOf(candidate: PsiElement, sourceParts: List<Part>): AsnExtractMatch? {
        val parts = partsOf(candidate) ?: return null
        if (parts.size < sourceParts.size) return null
        if (parts.map { it.text } == sourceParts.map { it.text }) {
            return AsnExtractMatch(AsnExtractMatchKind.IDENTICAL, candidate.textRange)
        }
        for (index in 0..parts.size - sourceParts.size) {
            val slice = parts.subList(index, index + sourceParts.size)
            if (slice.map { it.text } != sourceParts.map { it.text }) continue
            val before = parts.subList(0, index)
            val after = parts.subList(index + sourceParts.size, parts.size)
            if (before.any { it.elementType != AsnTypes.TAG } || after.any { it.elementType != AsnTypes.CONSTRAINT }) {
                continue
            }
            return AsnExtractMatch(
                AsnExtractMatchKind.COMPLETE,
                TextRange(slice.first().range.startOffset, slice.last().range.endOffset),
            )
        }
        return null
    }

    /**
     * The significant parts of [typeNotation] in order, `null` if it is empty or has an error in it.
     */
    private fun partsOf(typeNotation: PsiElement): List<Part>? {
        if (typeNotation.textLength == 0 || PsiTreeUtil.hasErrorElements(typeNotation)) return null
        val parts = generateSequence(typeNotation.firstChild) { it.nextSibling }
            .filter { it !is PsiWhiteSpace && it !is PsiComment && it.textLength > 0 }
            .map { Part(it.node?.elementType, tokenTextOf(it), it.textRange) }
            .toList()
        return parts.takeIf { it.isNotEmpty() }
    }

    /**
     * The text of [element] as its tokens joined with a single blank, so the layout does not matter.
     */
    private fun tokenTextOf(element: PsiElement): String =
        SyntaxTraverser.psiTraverser(element)
            .filter { it.firstChild == null && it !is PsiWhiteSpace && it !is PsiComment && it.textLength > 0 }
            .joinToString(" ") { it.text }
}
