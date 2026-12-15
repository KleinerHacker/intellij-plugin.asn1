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
import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * The quickfix of the weak warning for a structure (`SEQUENCE`, `SET`, `CHOICE`) written out in a value assignment:
 * it does the same as [AsnExtractTypeIntention], the intention itself is not offered there. Works on incomplete
 * trees: an invalid [valueAssignment] (e.g. already changed by another write) makes the fix unavailable instead of
 * failing.
 */
class AsnExtractTypeFix(private val valueAssignment: PsiElement) : IntentionAction {
    /**
     * The quickfix label, shown in the intention popup.
     */
    override fun getText(): String = AsnBundle.message("quickfix.type.extract")

    /**
     * The intention family name, identical to [getText] since this fix has no further grouping.
     */
    override fun getFamilyName(): String = text

    /**
     * Available as long as the type of [valueAssignment] can still be extracted and an [editor] is given.
     */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        editor != null && AsnExtractTypeSupport.isExtractable(valueAssignment)

    /**
     * Extracts the type, see [AsnExtractTypeSupport.extract].
     */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        editor ?: return
        AsnExtractTypeSupport.extract(project, editor, valueAssignment)
    }

    /**
     * The action starts the in place rename, so it runs on its own and opens the write action itself.
     */
    override fun startInWriteAction(): Boolean = false

    /**
     * No preview: the in place rename cannot run on a copy of the file.
     */
    override fun generatePreview(project: Project, editor: Editor, file: PsiFile): IntentionPreviewInfo =
        IntentionPreviewInfo.EMPTY
}
