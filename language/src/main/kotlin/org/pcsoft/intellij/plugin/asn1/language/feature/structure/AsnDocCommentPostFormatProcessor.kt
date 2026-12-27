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

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.codeStyle.CodeStyleSettings
import com.intellij.psi.impl.source.codeStyle.PostFormatProcessor
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.AsnFile
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnCodeStyleSettings

/**
 * Lays out the documentation comments with [AsnDocCommentFormatting] behind the formatter, which only changes the
 * whitespace between the tokens and not the lines of a comment. Works on *Reformat Code* for a whole file or a selection
 * and can be turned off in the code style settings.
 */
class AsnDocCommentPostFormatProcessor : PostFormatProcessor {
    /** Lays out the comment [source] or every comment inside it and returns the element which takes its place. */
    override fun processElement(source: PsiElement, settings: CodeStyleSettings): PsiElement {
        if (!appliesTo(source.containingFile, settings)) return source
        if (source is AsnBlockComment) return formatted(source)
        PsiTreeUtil.findChildrenOfType(source, AsnBlockComment::class.java).reversed().forEach { formatted(it) }
        return source
    }

    /** Lays out every comment of [source] which [rangeToReformat] touches and returns the range behind the changes. */
    override fun processText(source: PsiFile, rangeToReformat: TextRange, settings: CodeStyleSettings): TextRange {
        if (!appliesTo(source, settings)) return rangeToReformat
        var change = 0
        // From the end, so the offsets of the comments in front stay valid.
        for (comment in PsiTreeUtil.findChildrenOfType(source, AsnBlockComment::class.java).reversed()) {
            if (!comment.textRange.intersectsStrict(rangeToReformat)) continue
            val length = comment.textLength
            change += formatted(comment).textLength - length
        }
        val start = rangeToReformat.startOffset
        return TextRange(start, maxOf(start, rangeToReformat.endOffset + change))
    }

    private fun appliesTo(file: PsiFile?, settings: CodeStyleSettings): Boolean =
        file is AsnFile && settings.getCustomSettings(AsnCodeStyleSettings::class.java).FORMAT_DOC_COMMENTS

    /** Replaces the text of [comment] by its layout and returns the comment which holds it. */
    private fun formatted(comment: AsnBlockComment): PsiElement {
        var previous = PsiTreeUtil.prevLeaf(comment)
        while (previous != null && previous.textLength == 0) previous = PsiTreeUtil.prevLeaf(previous)
        // A comment behind other text of its line stays as it is.
        val indent = when {
            previous == null -> ""
            previous !is PsiWhiteSpace -> return comment
            '\n' !in previous.text && previous.textRange.startOffset != 0 -> return comment
            else -> previous.text.substringAfterLast('\n')
        }
        val text = AsnDocCommentFormatting.formatted(comment.text, indent) ?: return comment
        return if (text == comment.text) comment else comment.replaceWithText(text).psi
    }
}
