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

import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFileFactory
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleDefinition

/**
 * Moves the module reported by [AsnMultipleModulesInspection] into a new file named [moduleName] plus the
 * extension of the current file, in the same directory. The module definition is removed from the current file
 * together with the whitespace in front of it, directly in the document, so the layout of the rest of the file stays
 * untouched. Does nothing if such a file already exists.
 */
class AsnMoveModuleToFileFix(private val moduleName: String) : LocalQuickFix {
    /**
     * The quickfix label, naming the target file without extension.
     */
    override fun getName(): String = AsnBundle.message("quickfix.module.move-to-file", moduleName)

    /**
     * The intention family name, shared by all instances regardless of the module name.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.module.move-to-file.family")

    /**
     * Creates the new file with the text of the module definition and removes the module from the current file.
     */
    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val element = descriptor.psiElement ?: return
        if (!element.isValid) return
        val module = PsiTreeUtil.getParentOfType(element, AsnModuleDefinition::class.java) ?: return
        val file = module.containingFile ?: return
        val directory = file.containingDirectory ?: return
        val target = AsnModuleFileSupport.fileName(file, moduleName)
        if (AsnModuleFileSupport.isBlocked(file, target)) return

        val manager = PsiDocumentManager.getInstance(project)
        val document = manager.getDocument(file) ?: return
        val whitespace = module.prevSibling as? PsiWhiteSpace
        val start = whitespace?.textRange?.startOffset ?: module.textRange.startOffset
        val end = module.textRange.endOffset
        val moduleText = module.text

        val newFile = PsiFileFactory.getInstance(project)
            .createFileFromText(target, AsnFileType, moduleText + "\n")
        directory.add(newFile)

        manager.doPostponedOperationsAndUnblockDocument(document)
        document.deleteString(start, end)
        manager.commitDocument(document)
    }

    /**
     * No preview, the fix creates a new file.
     */
    override fun generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
        IntentionPreviewInfo.EMPTY
}
