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
 * The quickfix of the error for a `UNIQUE` keyword behind a type field of an information object class (X.681
 * clause 9.4: only a value field can be unique): it removes the keyword [uniqueToken] together with the whitespace in
 * front of it. Works on the tree, so it also serves the preview.
 */
class AsnRemoveUniqueFix(uniqueToken: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(uniqueToken) {
    /**
     * The quickfix label.
     */
    override fun getText(): String = AsnBundle.message("quickfix.class-field.remove-unique")

    /**
     * The family name shared by every field.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.class-field.remove-unique.family")

    /**
     * Removes the keyword [startElement] and the whitespace in front of it.
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        val node = startElement.node ?: return
        val parent = node.treeParent ?: return
        val previous = node.treePrev
        val first = if (previous != null && previous.elementType == TokenType.WHITE_SPACE) previous else node
        parent.removeRange(first, node.treeNext)
    }
}
