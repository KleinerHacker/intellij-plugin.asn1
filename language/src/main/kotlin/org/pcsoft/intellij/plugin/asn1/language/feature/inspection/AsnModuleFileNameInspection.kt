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

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.LocalQuickFix
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElementVisitor
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFile

/**
 * Reports a file whose first module definition is named differently from the file (without its extension). Only
 * the first module is checked; further modules are reported by [AsnMultipleModulesInspection]. Offers to rename
 * the module after the file ([AsnRenameModuleToFileNameFix]; a file name that is no valid module reference is adapted
 * by [AsnModuleFileSupport.toModuleReference], e.g. `test` to `Test`, and the file is then renamed to the adapted name
 * as well unless such a file exists) and to rename the file after the module ([AsnRenameFileToModuleNameFix], only if
 * no such file exists yet).
 */
class AsnModuleFileNameInspection : LocalInspectionTool() {
    /**
     * Visits the file itself once and compares the name of its first module with the file name.
     */
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor =
        object : PsiElementVisitor() {
            override fun visitFile(file: PsiFile) {
                if (file is AsnFile) check(file, holder)
            }
        }

    private fun check(file: AsnFile, holder: ProblemsHolder) {
        val module = AsnModuleFileSupport.modules(file).firstOrNull() ?: return
        val nameElement = AsnModuleFileSupport.nameElement(module) ?: return
        val baseName = AsnModuleFileSupport.baseName(file) ?: return
        val moduleName = nameElement.text
        if (moduleName.isEmpty() || moduleName == baseName) return

        val fixes = mutableListOf<LocalQuickFix>()
        val moduleReference = AsnModuleFileSupport.toModuleReference(baseName)
        if (moduleReference != null && moduleReference != moduleName) {
            val renameFile = moduleReference != baseName &&
                !AsnModuleFileSupport.isBlocked(file, AsnModuleFileSupport.fileName(file, moduleReference))
            fixes += AsnRenameModuleToFileNameFix(moduleReference, renameFile)
        }
        if (!AsnModuleFileSupport.isBlocked(file, AsnModuleFileSupport.fileName(file, moduleName))) {
            fixes += AsnRenameFileToModuleNameFix(moduleName)
        }
        holder.registerProblem(
            nameElement,
            AsnBundle.message("inspection.module.file-name.problem", moduleName, baseName),
            *fixes.toTypedArray(),
        )
    }
}
