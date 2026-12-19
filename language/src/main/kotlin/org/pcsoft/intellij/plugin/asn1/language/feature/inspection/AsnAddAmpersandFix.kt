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

import com.intellij.codeInspection.LocalQuickFixAndIntentionActionOnPsiElement
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * The quickfix of the error for the name of an information object class field that is written without its ampersand
 * (X.681 clause 9.4, e.g. `code` instead of `&code`, in the field list or in the `WITH SYNTAX` list): it writes the
 * ampersand in front of the name [nameElement]. Works on the document and re-parses it, as a word without ampersand
 * can be a plain word of the list before, but a field reference afterwards; this also serves the preview.
 */
class AsnAddAmpersandFix(nameElement: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(nameElement) {
    private val name: String = nameElement.text

    /**
     * The quickfix label, naming the field with its ampersand.
     */
    override fun getText(): String = AsnBundle.message("quickfix.class-field.add-ampersand", name)

    /**
     * The family name shared by every field.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.class-field.add-ampersand.family")

    /**
     * Writes the ampersand in front of the name [startElement].
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        val document = psiFile.viewProvider.document ?: return
        document.insertString(startElement.textRange.startOffset, "&")
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }
}
