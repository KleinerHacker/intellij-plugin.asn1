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
 * Removes the class keyword [classToken] of a tag, together with the whitespace behind it, so the tag becomes
 * context-specific: `[UNIVERSAL 2] INTEGER` becomes `[2] INTEGER`. Offered for the class `UNIVERSAL`, which
 * X.680 (07/2002) clause 30.4 reserves for the types of X.680 itself (reported by `AsnTagAnnotator`).
 */
class AsnRemoveTagClassFix(classToken: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(classToken) {
    private val keyword: String = classToken.text

    /**
     * The quickfix label, naming the class that is removed.
     */
    override fun getText(): String = AsnBundle.message("quickfix.tag.remove-class", keyword)

    /**
     * The family name shared by every class.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.tag.remove-class.family")

    /**
     * Removes the keyword [startElement] and the whitespace behind it. Works on the tree, so it also serves the
     * preview.
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        val node = startElement.node ?: return
        val parent = node.treeParent ?: return
        val next = node.treeNext
        val end = if (next != null && next.elementType == TokenType.WHITE_SPACE) next.treeNext else next
        parent.removeRange(node, end)
    }
}
