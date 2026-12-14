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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Edits an object identifier in the code: shows it in the [AsnObjectIdentifierDialog] and writes the result back.
 */
object AsnOidEditor {
    /**
     * Opens the [AsnObjectIdentifierDialog] for the object identifier whose opening brace is [openBrace], filled
     * with the arcs in the code. With OK the arcs in the code are replaced by the result of the dialog.
     *
     * @return Whether the code was changed.
     */
    fun edit(openBrace: PsiElement): Boolean = edit(openBrace) { project, arcs ->
        val dialog = AsnObjectIdentifierDialog(project, arcs)
        if (dialog.showAndGet()) dialog.resultText else null
    }

    /**
     * Like [edit], but the new object identifier is asked from [ask] (`null` cancels), so the way of asking can be
     * replaced. The object identifier is located again before writing, because the code may have changed while the
     * dialog was open; if it cannot be read any more, nothing is written.
     *
     * @return Whether the code was changed.
     */
    fun edit(openBrace: PsiElement, ask: (com.intellij.openapi.project.Project, List<AsnOidArc>) -> String?): Boolean {
        val location = AsnOidLocator.locate(openBrace) ?: return false
        val result = ask(openBrace.project, location.arcs)?.trim()
        if (result.isNullOrEmpty()) return false
        return write(openBrace, result)
    }

    private fun write(openBrace: PsiElement, result: String): Boolean {
        val current = AsnOidLocator.locate(openBrace) ?: return false
        val file = openBrace.containingFile ?: return false
        val project = openBrace.project
        val documentManager = PsiDocumentManager.getInstance(project)
        val document = documentManager.getDocument(file) ?: return false
        val range = current.innerRange
        WriteCommandAction.runWriteCommandAction(project, AsnBundle.message("oid.edit.command"), null, Runnable {
            documentManager.commitDocument(document)
            document.replaceString(range.startOffset, range.endOffset, " $result ")
            documentManager.commitDocument(document)
        }, file)
        return true
    }
}
