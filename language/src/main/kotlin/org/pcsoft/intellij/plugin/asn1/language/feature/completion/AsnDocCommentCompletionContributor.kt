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

package org.pcsoft.intellij.plugin.asn1.language.feature.completion

import com.intellij.codeInsight.AutoPopupController
import com.intellij.codeInsight.completion.CompletionContributor
import com.intellij.codeInsight.completion.CompletionParameters
import com.intellij.codeInsight.completion.CompletionResultSet
import com.intellij.codeInsight.completion.InsertionContext
import com.intellij.codeInsight.lookup.LookupElement
import com.intellij.codeInsight.lookup.LookupElementBuilder
import com.intellij.openapi.project.DumbAware
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport.CompletionKind
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentTargetSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Completion inside a documentation comment: the known tags behind "@", the definitions of the module behind `@ref`
 * and `@see`
 * and the names not described yet behind `@field` and `@param`. Nothing else is offered there, and a tag only where it
 * is of use.
 */
class AsnDocCommentCompletionContributor : CompletionContributor(), DumbAware {
    /** Offers what may be written at the caret of a documentation comment. */
    override fun fillCompletionVariants(parameters: CompletionParameters, result: CompletionResultSet) {
        val comment = parameters.position as? AsnBlockComment ?: return
        val text = comment.text
        val caret = parameters.offset - comment.textRange.startOffset
        if (caret !in 0..text.length) return
        val context = AsnDocCommentSupport.completionContextAt(text.substring(0, caret)) ?: return

        val matching = result.withPrefixMatcher(context.prefix)
        when (context.kind) {
            CompletionKind.TAG -> AsnDocTag.entries
                .filter { AsnDocCommentTargetSupport.fitsAt(comment, it.place) }
                .forEach { matching.addElement(tagElement(it)) }
            CompletionKind.INLINE_TAG -> matching.addElement(tagElement(AsnDocTag.REF))
            CompletionKind.REF, CompletionKind.SEE -> AsnDocCommentTargetSupport.definitionsOf(comment)
                .map { it.first }
                .distinct()
                .forEach { matching.addElement(LookupElementBuilder.create(it)) }

            CompletionKind.FIELD -> {
                // The tag being typed does not describe its name yet.
                val described = AsnDocCommentSupport.tagsOf(text)
                    .filter { it.tag?.describesMember == true && it.valueRange?.containsOffset(caret) != true }
                    .mapNotNull { it.value }
                    .toSet()
                AsnDocCommentTargetSupport.fieldsOf(comment)
                    .map { it.first }
                    .distinct()
                    .filter { it !in described }
                    .forEach { matching.addElement(LookupElementBuilder.create(it)) }
            }
        }
        result.stopHere()
    }

    private fun tagElement(tag: AsnDocTag): LookupElement {
        val element = LookupElementBuilder.create(tag.word).withPresentableText("@${tag.word}")
        if (tag != AsnDocTag.REF && !tag.describesMember) return element
        return element.withInsertHandler { context, _ -> continueWithName(context) }
    }

    /** Writes the blank behind `@ref`, `@field` or `@param` and offers the names right away. */
    private fun continueWithName(context: InsertionContext) {
        if (context.completionChar == ' ') context.setAddCompletionChar(false)
        val editor = context.editor
        val tail = editor.caretModel.offset
        val text = context.document.charsSequence
        // A blank which only separates the closing of the comment stays behind the name.
        val written = tail < text.length && text[tail] == ' ' && text.getOrNull(tail + 1) != '*'
        if (!written) context.document.insertString(tail, " ")
        editor.caretModel.moveToOffset(tail + 1)
        AutoPopupController.getInstance(context.project).scheduleAutoPopup(editor)
    }
}
