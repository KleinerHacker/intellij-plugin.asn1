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

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnStringSupport

/**
 * Writes a character string that spans several lines in one line again. Every line break is removed together with
 * the spaces and tabs around it, exactly the characters that are no part of the value anyway (X.680 clause 11.14.1),
 * so the value of the string does not change. Works on incomplete trees: a [string] that is no longer valid or no
 * longer spans several lines (e.g. already changed by another write) makes the fix unavailable instead of failing.
 */
class AsnJoinMultiLineStringFix(private val string: PsiElement) : IntentionAction {
    /**
     * The quickfix label, shown in the intention popup.
     */
    override fun getText(): String = AsnBundle.message("quickfix.string.join-lines")

    /**
     * The intention family name, identical to [getText] since this fix has no further grouping.
     */
    override fun getFamilyName(): String = text

    /**
     * Available as long as [string] is still a multi-line string of a valid tree and an [editor] is given to write to.
     */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        string.isValid && editor != null && AsnStringSupport.isMultiLine(string)

    /**
     * Replaces the text of [string] by its one-line form.
     */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val document = editor?.document ?: return
        if (!string.isValid) return
        val range = string.textRange
        document.replaceString(range.startOffset, range.endOffset, AsnStringSupport.joined(string.text))
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /**
     * Runs inside a write action, like every intention action that mutates the document.
     */
    override fun startInWriteAction(): Boolean = true
}
