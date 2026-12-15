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

package org.pcsoft.intellij.plugin.asn1.action

import com.intellij.ide.util.PsiNavigationSupport
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.AsnIcons
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType

/**
 * The entry *ASN.1 File* in the *New* menu of the project view: asks for the module and the file name in the
 * [AsnNewFileDialog], then creates the file in the selected directory as one undoable command and opens it. An
 * already existing file is never overwritten.
 */
class AsnNewFileAction : AnAction(
    { AsnBundle.message("new-file.action.text") },
    { AsnBundle.message("new-file.action.description") },
    AsnIcons.FILE,
), DumbAware {
    /**
     * The state does not depend on anything slow, so it is evaluated on a background thread.
     */
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    /**
     * Visible if there is a project and a directory selected in the view.
     */
    override fun update(e: AnActionEvent) {
        val view = e.getData(LangDataKeys.IDE_VIEW)
        e.presentation.isEnabledAndVisible = e.project != null && view != null && view.directories.isNotEmpty()
    }

    /**
     * Asks for the new file and creates it.
     */
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val view = e.getData(LangDataKeys.IDE_VIEW) ?: return
        val directory = view.orChooseDirectory ?: return
        val dialog = AsnNewFileDialog(project, directory.virtualFile)
        if (!dialog.showAndGet()) return
        val file = createFile(project, directory, dialog.fileName, dialog.text) ?: return
        view.selectElement(file)
        file.virtualFile?.let { PsiNavigationSupport.getInstance().createNavigatable(project, it, -1).navigate(true) }
    }

    /**
     * Creates the file [fileName] with [text] in [directory] as one undoable command; returns it, or `null` if a file
     * of that name already exists (nothing is changed then) or it could not be created.
     */
    fun createFile(project: Project, directory: PsiDirectory, fileName: String, text: String): PsiFile? {
        if (directory.virtualFile.findChild(fileName) != null) return null
        return WriteCommandAction.writeCommandAction(project)
            .withName(AsnBundle.message("new-file.command.name"))
            .compute<PsiFile?, RuntimeException> {
                val file = PsiFileFactory.getInstance(project).createFileFromText(fileName, AsnFileType, text)
                directory.add(file) as? PsiFile
            }
    }
}
