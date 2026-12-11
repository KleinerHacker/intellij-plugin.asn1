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

import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport

/**
 * Tags every component of the `SEQUENCE`, `SET` or `CHOICE` at the caret with consecutive context-specific tags
 * `[0]`, `[1]`, ... in their order (ITU-T X.680 (07/2002) clause 30.1). Tags the components have already are
 * replaced. In a module with `AUTOMATIC TAGS` this turns off the automatic tagging of the list (clauses 24.2 and
 * 28.2), the components keep the same tags as before.
 */
class AsnNumberComponentTagsIntention : PsiElementBaseIntentionAction() {
    /**
     * The label.
     */
    override fun getText(): String = AsnBundle.message("intention.component-tags.number")

    /**
     * The family name, identical to [getText].
     */
    override fun getFamilyName(): String = text

    /**
     * Available on the keyword or inside the component list of a type with at least one component that has a type.
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val list = AsnTagEditing.componentTypeListAt(element) ?: return false
        return AsnComponentTypeSupport.componentTypesOf(list).any { AsnTagSupport.typeNotationOfComponent(it) != null }
    }

    /**
     * Writes `[n] ` in front of the type of the n-th component, in place of its tags.
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        val document = editor?.document ?: return
        val list = AsnTagEditing.componentTypeListAt(element) ?: return
        val types = AsnComponentTypeSupport.componentTypesOf(list).map { AsnTagSupport.typeNotationOfComponent(it) }
        // From the end, so the offsets of the components in front stay valid.
        for (index in types.indices.reversed()) {
            val typeNotation = types[index] ?: continue
            val tag = "[$index] "
            val range = AsnTagEditing.tagsRange(typeNotation)
            if (range != null) {
                document.replaceString(range.startOffset, range.endOffset, tag)
            } else {
                document.insertString(typeNotation.textRange.startOffset, tag)
            }
        }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }
}
