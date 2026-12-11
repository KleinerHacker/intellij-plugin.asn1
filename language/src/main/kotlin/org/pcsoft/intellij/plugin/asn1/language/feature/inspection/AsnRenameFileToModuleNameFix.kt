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
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Renames the file of the module reported by [AsnModuleFileNameInspection] to [moduleName], keeping the extension
 * of the file (`asn` or `asn1`). Does nothing if a file of that name already exists next to it.
 */
class AsnRenameFileToModuleNameFix(private val moduleName: String) : LocalQuickFix {
    /**
     * The quickfix label, naming the new file name without extension.
     */
    override fun getName(): String = AsnBundle.message("quickfix.file.rename", moduleName)

    /**
     * The intention family name, shared by all instances regardless of the target name.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.file.rename.family")

    /**
     * Renames the file containing the reported element, unless the target name is taken in the meantime.
     */
    override fun applyFix(project: Project, descriptor: ProblemDescriptor) {
        val element = descriptor.psiElement ?: return
        if (!element.isValid) return
        val file = element.containingFile ?: return
        val target = AsnModuleFileSupport.fileName(file, moduleName)
        if (AsnModuleFileSupport.isBlocked(file, target)) return
        file.name = target
    }

    /**
     * No text changes to preview, the fix only renames the file.
     */
    override fun generatePreview(project: Project, previewDescriptor: ProblemDescriptor): IntentionPreviewInfo =
        IntentionPreviewInfo.EMPTY
}
