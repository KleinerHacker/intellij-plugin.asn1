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

import com.intellij.codeInsight.completion.CompletionConfidence
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.util.ThreeState
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport

/**
 * The platform skips the automatic completion popup inside comments. This allows it where a documentation comment
 * takes a tag or the name of a tag.
 */
class AsnDocCommentCompletionConfidence : CompletionConfidence() {
    /** [ThreeState.NO] where something of a tag may be written, otherwise the decision is left to the platform. */
    override fun shouldSkipAutopopup(
        editor: Editor,
        contextElement: PsiElement,
        psiFile: PsiFile,
        offset: Int,
    ): ThreeState {
        val comment = contextElement as? AsnBlockComment ?: return ThreeState.UNSURE
        val text = comment.text
        val caret = offset - comment.textRange.startOffset
        if (caret !in 0..text.length) return ThreeState.UNSURE
        return if (AsnDocCommentSupport.completionContextAt(text.substring(0, caret)) != null) {
            ThreeState.NO
        } else {
            ThreeState.UNSURE
        }
    }
}
