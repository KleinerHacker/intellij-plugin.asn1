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

import com.intellij.ide.PasteProvider
import com.intellij.ide.util.PsiNavigationSupport
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.LangDataKeys
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiDirectory
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiFileFactory
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnModuleFileSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import java.awt.datatransfer.DataFlavor

/**
 * Pastes ASN.1 text from the clipboard into the project view as new files: every module definition of the text
 * becomes a file `<module name>.asn` in the selected directory. The text in front of a module (e.g. a comment)
 * goes with that module, text behind the last module with the last one. Nothing is created if a target file
 * already exists or a module name occurs twice; an error is shown instead. Text without a module definition is
 * left to the other paste providers of the IDE.
 *
 * Registered first among the paste providers: the Java provider also accepts ASN.1 text, since Java parses any
 * text into an implicitly declared class, but then creates nothing, so the paste would silently get lost. Only a
 * module with its `DEFINITIONS` keyword counts, so Java or Kotlin code is never taken for ASN.1.
 */
class AsnFilePasteProvider : PasteProvider {
    /**
     * A module of the pasted text: its [name] and the [text] of the file created for it.
     */
    data class PastedModule(val name: String, val text: String) {
        /**
         * The name of the file created for this module.
         */
        val fileName: String get() = "$name.${AsnFileType.defaultExtension}"
    }

    /**
     * Checked on a background thread, since the clipboard text is parsed.
     */
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    /**
     * Possible whenever it is enabled, see [isPasteEnabled].
     */
    override fun isPastePossible(dataContext: DataContext): Boolean = isPasteEnabled(dataContext)

    /**
     * Enabled if there is a project, a target directory in the view and clipboard text with at least one named
     * module definition, and the clipboard does not hold a file list (which the IDE pastes as files itself).
     */
    override fun isPasteEnabled(dataContext: DataContext): Boolean {
        val project = CommonDataKeys.PROJECT.getData(dataContext) ?: return false
        val view = LangDataKeys.IDE_VIEW.getData(dataContext) ?: return false
        if (view.directories.isEmpty()) return false
        val text = clipboardText() ?: return false
        return split(project, text).isNotEmpty()
    }

    /**
     * Creates one file per module of the clipboard text in the chosen directory, as one undoable command, and
     * opens them; reports an error and creates nothing if a target file exists or a module name is duplicated.
     */
    override fun performPaste(dataContext: DataContext) {
        val project = CommonDataKeys.PROJECT.getData(dataContext) ?: return
        val view = LangDataKeys.IDE_VIEW.getData(dataContext) ?: return
        val text = clipboardText() ?: return
        val modules = split(project, text)
        if (modules.isEmpty()) return
        val directory = view.orChooseDirectory ?: return

        val error = conflict(directory, modules)
        if (error != null) {
            Messages.showErrorDialog(project, error, AsnBundle.message("paste.error.title"))
            return
        }

        val files = WriteCommandAction.writeCommandAction(project)
            .withName(AsnBundle.message("paste.command.name"))
            .withGlobalUndo()
            .compute<List<VirtualFile>, RuntimeException> { create(project, directory, modules) }
        open(project, files)
    }

    /**
     * Splits [text] into its named modules. Each module gets the text from the end of the preceding module up to
     * its own end, the last one also the text behind it; every part is trimmed and ends with a line break. Only a
     * module with a name and the `DEFINITIONS` keyword counts. An empty list if the text holds no such module.
     */
    fun split(project: Project, text: String): List<PastedModule> {
        val parsed = PsiFileFactory.getInstance(project).createFileFromText("paste.asn", AsnLanguage, text)
        val named = AsnModuleFileSupport.modules(parsed).mapNotNull { module ->
            if (module.node.findChildByType(AsnTypes.DEFINITIONS) == null) return@mapNotNull null
            val name = AsnModuleFileSupport.nameElement(module)?.text
            if (name.isNullOrEmpty()) null else name to module.textRange.endOffset
        }
        var start = 0
        return named.mapIndexed { index, (name, end) ->
            val stop = if (index == named.lastIndex) text.length else end
            val part = text.substring(start, stop).trim() + "\n"
            start = stop
            PastedModule(name, part)
        }
    }

    private fun clipboardText(): String? {
        val manager = CopyPasteManager.getInstance()
        if (manager.areDataFlavorsAvailable(DataFlavor.javaFileListFlavor)) return null
        val text: String = manager.getContents(DataFlavor.stringFlavor) ?: return null
        return StringUtil.convertLineSeparators(text)
    }

    private fun conflict(directory: PsiDirectory, modules: List<PastedModule>): String? {
        val duplicates = modules.groupBy { it.name }.filterValues { it.size > 1 }.keys
        if (duplicates.isNotEmpty()) {
            return AsnBundle.message("paste.error.duplicate-module", duplicates.joinToString(", "))
        }
        val existing = modules.map { it.fileName }.filter { directory.virtualFile.findChild(it) != null }
        if (existing.isNotEmpty()) {
            return AsnBundle.message("paste.error.file-exists", existing.joinToString(", "))
        }
        return null
    }

    private fun create(project: Project, directory: PsiDirectory, modules: List<PastedModule>): List<VirtualFile> {
        val factory = PsiFileFactory.getInstance(project)
        return modules.mapNotNull { module ->
            val file = factory.createFileFromText(module.fileName, AsnFileType, module.text)
            (directory.add(file) as? PsiFile)?.virtualFile
        }
    }

    private fun open(project: Project, files: List<VirtualFile>) {
        val navigation = PsiNavigationSupport.getInstance()
        for (file in files.asReversed()) {
            navigation.createNavigatable(project, file, -1).navigate(file == files.first())
        }
    }
}
