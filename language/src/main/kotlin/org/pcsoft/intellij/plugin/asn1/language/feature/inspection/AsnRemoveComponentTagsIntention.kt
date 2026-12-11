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
 * Removes the tags of every component of the `SEQUENCE`, `SET` or `CHOICE` at the caret, together with their modes:
 * `a [0] IMPLICIT INTEGER` becomes `a INTEGER`. Only the direct components are changed, not the components of a nested
 * type. In a module with `AUTOMATIC TAGS` the list is tagged automatically afterwards (ITU-T X.680 (07/2002) clauses
 * 24.2 and 28.2).
 */
class AsnRemoveComponentTagsIntention : PsiElementBaseIntentionAction() {
    /**
     * The label.
     */
    override fun getText(): String = AsnBundle.message("intention.component-tags.remove")

    /**
     * The family name, identical to [getText].
     */
    override fun getFamilyName(): String = text

    /**
     * Available on the keyword or inside the component list of a type with at least one tagged component.
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val list = AsnTagEditing.componentTypeListAt(element) ?: return false
        return AsnComponentTypeSupport.componentTypesOf(list).any { component ->
            AsnTagSupport.typeNotationOfComponent(component)?.let { AsnTagSupport.tagsOf(it).isNotEmpty() } ?: false
        }
    }

    /**
     * Removes the tags in front of the type of each component.
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        val document = editor?.document ?: return
        val list = AsnTagEditing.componentTypeListAt(element) ?: return
        val ranges = AsnComponentTypeSupport.componentTypesOf(list)
            .mapNotNull { AsnTagSupport.typeNotationOfComponent(it)?.let(AsnTagEditing::tagsRange) }
        // From the end, so the offsets of the components in front stay valid.
        for (range in ranges.asReversed()) {
            document.deleteString(range.startOffset, range.endOffset)
        }
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }
}
