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
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Removes the minus sign [minus] of a number, together with the whitespace behind it: `-0` becomes `0`. Offered for a
 * negative zero, whose sign has no effect (reported by `AsnAnnotator`).
 */
class AsnRemoveMinusFix(minus: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(minus) {
    /**
     * The quickfix label.
     */
    override fun getText(): String = AsnBundle.message("quickfix.number.remove-minus")

    /**
     * The family name shared by every minus sign.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.number.remove-minus.family")

    /**
     * Removes the minus sign [startElement] and the whitespace behind it. Works on the tree, so it also serves the
     * preview.
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        val node = startElement.node ?: return
        val parent = node.treeParent ?: return
        val next = node.treeNext
        val end = if (next != null && next.elementType == TokenType.WHITE_SPACE) next.treeNext else next
        if (end == null) parent.removeChild(node) else parent.removeRange(node, end)
    }
}
