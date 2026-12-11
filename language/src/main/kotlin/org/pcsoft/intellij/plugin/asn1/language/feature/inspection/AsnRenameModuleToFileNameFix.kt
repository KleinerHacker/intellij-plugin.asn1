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

import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemDescriptor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Renames the module whose name token is reported by [AsnModuleFileNameInspection] to [moduleName], the name of its
 * file without the extension, adapted to a valid module reference if necessary. Only the text of the name token is
 * replaced in the document, so the whitespace and layout around it stay untouched. The grammar has no `IMPORTS` yet,
 * so there are no references to the module that would need renaming.
 *
 * With [renameFile] the file is renamed to [moduleName] as well (keeping its extension), so that an adapted name,
 * e.g. `Test` for `test.asn`, ends the difference between module and file instead of leaving a new one.
 */
class AsnRenameModuleToFileNameFix(
    private val moduleName: String,
    private val renameFile: Boolean = false,
) : LocalQuickFix {
    /**
     * The quickfix label, naming the new module (and file) name.
     */
    override fun getName(): String = AsnBundle.message(
        if (renameFile) "quickfix.module-and-file.rename" else "quickfix.module.rename",
        moduleName,
    )

    /**
     * The intention family name, shared by all instances regardless of the target name.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.module.rename.family")

    /**
     * Replaces the text of the reported name token by [moduleName] and, with [renameFile], renames the file after it.
     * Does nothing if the token is gone or the file has no document. The file is not renamed in the non-physical copy
     * of the intention preview, nor if another file of the target name exists meanwhile.
     */
    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val nameElement = descriptor.psiElement ?: return
        if (!nameElement.isValid) return
        val file = nameElement.containingFile ?: return
        val manager = PsiDocumentManager.getInstance(project)
        val document = manager.getDocument(file) ?: return
        manager.doPostponedOperationsAndUnblockDocument(document)
        val range = nameElement.textRange
        document.replaceString(range.startOffset, range.endOffset, moduleName)
        manager.commitDocument(document)

        if (!renameFile || !file.isPhysical) return
        val fileName = AsnModuleFileSupport.fileName(file, moduleName)
        if (file.name == fileName || AsnModuleFileSupport.isBlocked(file, fileName)) return
        file.name = fileName
    }
}
