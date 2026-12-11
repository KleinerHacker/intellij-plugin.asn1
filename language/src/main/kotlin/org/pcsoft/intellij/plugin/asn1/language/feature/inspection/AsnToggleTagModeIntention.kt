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

import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode

/**
 * Switches the mode of the tag at the caret (ITU-T X.680 (07/2002) clause 30.5): a written `IMPLICIT` becomes
 * `EXPLICIT` and vice versa; without a written mode the opposite of the mode the tag has by the tag default of the
 * module ([AsnTagSupport.impliedModeOf]) is written behind it. `IMPLICIT` is never offered in front of an untagged
 * `CHOICE`, which clause 30.8 forbids.
 */
class AsnToggleTagModeIntention : PsiElementBaseIntentionAction() {
    /**
     * The family name shared by every target mode.
     */
    override fun getFamilyName(): String = AsnBundle.message("intention.tag.toggle-mode.family")

    /**
     * Available inside a complete tag whose mode can be switched; sets the text naming the target mode.
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val tag = AsnTagEditing.tagAt(element) ?: return false
        if (AsnTagEditing.closingBracketOf(tag) == null) return false
        val target = targetModeOf(tag)
        if (target == AsnTagMode.IMPLICIT && AsnTagSupport.isUntaggedChoiceBehind(tag)) return false
        text = AsnBundle.message("intention.tag.toggle-mode", target.keyword)
        return true
    }

    /**
     * Replaces the written mode by the other one, or writes the target mode behind the `]`.
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        val document = editor?.document ?: return
        val tag = AsnTagEditing.tagAt(element) ?: return
        val target = targetModeOf(tag)
        val modeToken = AsnTagSupport.modeTokenOf(tag)
        if (modeToken != null) {
            document.replaceString(modeToken.textRange.startOffset, modeToken.textRange.endOffset, target.keyword)
        } else {
            val closing = AsnTagEditing.closingBracketOf(tag) ?: return
            document.insertString(closing.textRange.endOffset, " ${target.keyword}")
        }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    private fun targetModeOf(tag: PsiElement): AsnTagMode =
        AsnTagSupport.writtenModeOf(tag)?.opposite ?: AsnTagSupport.impliedModeOf(tag).opposite
}
