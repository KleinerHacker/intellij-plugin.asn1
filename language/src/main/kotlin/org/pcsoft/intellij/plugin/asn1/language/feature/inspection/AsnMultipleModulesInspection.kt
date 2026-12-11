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
 * Reports every module definition of a file behind the first one, on its module name. X.680 allows any number of
 * modules in one file, so this is only a hint towards one module per file. Offers to move the module into a file
 * of its own ([AsnMoveModuleToFileFix]), only if no file of that name exists yet.
 */
class AsnMultipleModulesInspection : LocalInspectionTool() {
    /**
     * Visits the file itself once and reports all of its modules but the first.
     */
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor =
        object : PsiElementVisitor() {
            override fun visitFile(file: PsiFile) {
                if (file is AsnFile) check(file, holder)
            }
        }

    private fun check(file: AsnFile, holder: ProblemsHolder) {
        for (module in AsnModuleFileSupport.modules(file).drop(1)) {
            val nameElement = AsnModuleFileSupport.nameElement(module) ?: continue
            val moduleName = nameElement.text
            if (moduleName.isEmpty()) continue

            val fixes = mutableListOf<LocalQuickFix>()
            if (!AsnModuleFileSupport.isBlocked(file, AsnModuleFileSupport.fileName(file, moduleName))) {
                fixes += AsnMoveModuleToFileFix(moduleName)
            }
            holder.registerProblem(
                nameElement,
                AsnBundle.message("inspection.module.multiple.problem", moduleName),
                *fixes.toTypedArray(),
            )
        }
    }
}
