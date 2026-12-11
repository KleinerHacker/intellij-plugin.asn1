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
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Removes the `IMPLICIT` or `EXPLICIT` keyword [modeToken] behind a tag, together with the whitespace in front of it:
 * `[0] IMPLICIT INTEGER` becomes `[0] INTEGER`. Offered for a mode that is redundant
 * ([AsnRedundantTagModeInspection]) and for `IMPLICIT` in front of an untagged `CHOICE`, which X.680 (07/2002)
 * clause 30.8 forbids (reported by `AsnTagAnnotator`); without it the tag is explicit, as clause 30.6 c requires.
 */
class AsnRemoveTagModeFix(modeToken: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(modeToken) {
    private val keyword: String = modeToken.text

    /**
     * The quickfix label, naming the keyword that is removed.
     */
    override fun getText(): String = AsnBundle.message("quickfix.tag.remove-mode", keyword)

    /**
     * The family name shared by both keywords.
     */
    override fun getFamilyName(): String = AsnBundle.message("quickfix.tag.remove-mode.family")

    /**
     * Removes the keyword [startElement] and the whitespace in front of it.
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        AsnTagEditing.removeWithLeadingWhitespace(startElement)
    }
}
