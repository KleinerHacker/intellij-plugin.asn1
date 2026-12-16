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
import com.intellij.psi.PsiNamedElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * The quickfix of the error for a type assignment name that does not start with an uppercase letter (X.680 clause
 * 12.2): it renames the declaration so that the first letter is an uppercase one (`person` becomes `Person`). Works on
 * incomplete trees: an invalid [nameElement] (e.g. already changed by another write) makes the fix unavailable instead
 * of failing.
 */
class AsnCapitalizeTypeNameFix(private val nameElement: PsiElement) : IntentionAction {
    private val newName = nameElement.text.replaceFirstChar { it.uppercaseChar() }

    /**
     * The quickfix label, shown in the intention popup, with the new name.
     */
    override fun getText(): String = AsnBundle.message("quickfix.type-assignment.capitalize", newName)

    /**
     * The intention family name.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.type-assignment.capitalize.family")

    /**
     * Available as long as [nameElement] is still a valid name of a type assignment that does not start with an
     * uppercase letter.
     */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        nameElement.isValid && nameElement.parent is PsiNamedElement && nameElement.text != newName

    /**
     * Renames the type assignment and every reference to it, see [AsnNameRenaming.rename].
     */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        AsnNameRenaming.rename(nameElement, newName)
    }

    /**
     * Runs inside a write action, like every intention action that mutates the document.
     */
    override fun startInWriteAction(): Boolean = true

    /**
     * The preview is computed from the text of the copied [file] at the range of the name, so the element of the
     * original file is never changed by it.
     */
    override fun generatePreview(project: Project, editor: Editor, file: PsiFile): IntentionPreviewInfo {
        val range = nameElement.takeIf { it.isValid }?.textRange ?: return IntentionPreviewInfo.EMPTY
        val original = file.text
        if (range.endOffset > original.length) return IntentionPreviewInfo.EMPTY
        val modified = original.replaceRange(range.startOffset, range.endOffset, newName)
        return IntentionPreviewInfo.CustomDiff(file.fileType, file.name, original, modified)
    }
}
