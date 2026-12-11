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
 * Removes the tag default [tagDefault] (e.g. `EXPLICIT TAGS`) from a module header, together with the whitespace in
 * front of it, so the elements around it stay separated by the whitespace that was there before: `DEFINITIONS
 * EXPLICIT TAGS ::=` becomes `DEFINITIONS ::=`. Offered for `EXPLICIT TAGS`, which is the tag default of a module
 * without one anyway (X.680 (07/2002) clause 12.2).
 */
class AsnRemoveTagDefaultFix(tagDefault: PsiElement) : LocalQuickFixAndIntentionActionOnPsiElement(tagDefault) {
    /**
     * The quickfix label.
     */
    override fun getText(): String = AsnBundle.message("quickfix.tag-default.remove")

    /**
     * The family name, identical to [getText] since this fix has no further grouping.
     */
    override fun getFamilyName(): String = text

    /**
     * Removes the tag default [startElement] and the whitespace in front of it.
     */
    override fun invoke(project: Project, psiFile: PsiFile, editor: Editor?, startElement: PsiElement, endElement: PsiElement) {
        AsnTagEditing.removeWithLeadingWhitespace(startElement)
    }
}
