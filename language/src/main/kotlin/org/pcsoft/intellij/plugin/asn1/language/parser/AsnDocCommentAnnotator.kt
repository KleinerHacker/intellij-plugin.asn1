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

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveDocTagFix
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDocCommentReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentTargetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocMarkdownSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocMarkdownStyle
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagPlace

/**
 * Highlights the Markdown of a documentation comment, colors its tags and the names behind `@ref`, `@field` and
 * `@param`, warns about unknown tags, about tags in the middle of a text and about tags in front of something where they
 * are of no use (see [AsnDocTagPlace]), and reports names that resolve to nothing.
 */
class AsnDocCommentAnnotator : Annotator, DumbAware {
    /** Highlights and checks a block comment; a comment which documents nothing has neither Markdown nor tags. */
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element !is AsnBlockComment) return
        for (span in AsnDocMarkdownSupport.spansOf(element.text)) {
            color(holder, span.range.shiftRight(element.textRange.startOffset), keyOf(span.style))
        }
        for (tag in AsnDocCommentSupport.misplacedTagsOf(element.text)) {
            holder.newAnnotation(HighlightSeverity.WARNING, AsnBundle.message("annotator.doc.tag-inline", tag.word))
                .range(tag.tagRange.shiftRight(element.textRange.startOffset))
                .create()
        }
        val tags = AsnDocCommentSupport.tagsOf(element.text)
        if (tags.isEmpty()) return

        val start = element.textRange.startOffset
        val references = element.references.filterIsInstance<AsnDocCommentReference>()
        for (tag in tags) {
            val tagRange = tag.tagRange.shiftRight(start)
            color(holder, tagRange, AsnSyntaxHighlighter.DOC_COMMENT_TAG)
            if (tag.tag == null) {
                holder.newAnnotation(
                    HighlightSeverity.WEAK_WARNING,
                    AsnBundle.message("annotator.doc.tag-unknown", tag.word),
                ).range(tagRange).create()
                continue
            }
            val place = tag.tag.place
            if (!AsnDocCommentTargetSupport.fitsAt(element, place)) {
                val key = when (place) {
                    AsnDocTagPlace.TYPE_DEFINITION -> "annotator.doc.tag-misplaced-type"
                    AsnDocTagPlace.DEFINITION -> "annotator.doc.tag-misplaced-definition"
                    else -> "annotator.doc.tag-misplaced"
                }
                val end = tag.valueRange?.endOffset ?: tag.tagRange.endOffset
                holder.newAnnotation(
                    HighlightSeverity.WARNING,
                    AsnBundle.message(key, tag.word),
                )
                    .range(TextRange(tag.tagRange.startOffset, end).shiftRight(start))
                    .withFix(AsnRemoveDocTagFix(element, tag.tagRange.startOffset, tag.word))
                    .create()
                continue
            }

            val valueRange = tag.valueRange ?: continue
            val reference = references.firstOrNull { it.rangeInElement == valueRange } ?: continue
            val range = valueRange.shiftRight(start)
            if (reference.resolve() != null) {
                color(holder, range, AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE)
            } else {
                val key = if (tag.tag == AsnDocTag.REF) "annotator.doc.ref-unresolved" else "annotator.doc.field-unresolved"
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message(key, tag.value.orEmpty()))
                    .range(range)
                    .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                    .create()
            }
        }
        // A name behind `@see` only has a reference if it is a definition, anything else there is text.
        for (tag in AsnDocCommentSupport.seeNamesOf(element.text)) {
            val range = tag.valueRange ?: continue
            if (references.any { it.rangeInElement == range }) {
                color(holder, range.shiftRight(start), AsnSyntaxHighlighter.DOC_COMMENT_TAG_VALUE)
            }
        }
    }

    private fun keyOf(style: AsnDocMarkdownStyle): TextAttributesKey = when (style) {
        AsnDocMarkdownStyle.BOLD -> AsnSyntaxHighlighter.DOC_COMMENT_BOLD
        AsnDocMarkdownStyle.ITALIC -> AsnSyntaxHighlighter.DOC_COMMENT_ITALIC
        AsnDocMarkdownStyle.STRIKETHROUGH -> AsnSyntaxHighlighter.DOC_COMMENT_STRIKETHROUGH
        AsnDocMarkdownStyle.CODE -> AsnSyntaxHighlighter.DOC_COMMENT_CODE
        AsnDocMarkdownStyle.LINK -> AsnSyntaxHighlighter.DOC_COMMENT_LINK
    }

    private fun color(holder: AnnotationHolder, range: TextRange, key: TextAttributesKey) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(range)
            .textAttributes(key)
            .create()
    }
}
