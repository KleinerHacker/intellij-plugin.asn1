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
import com.intellij.codeInsight.intention.preview.IntentionPreviewInfo
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import org.pcsoft.intellij.plugin.asn1.AsnBundle

/**
 * Extracts the type of the value assignment or type assignment at the caret into a type assignment of its own
 * (`x INTEGER (1..9) ::= 5` becomes `X ::= INTEGER (1..9)` and `x X ::= 5`, `P ::= SEQUENCE { ... }` becomes
 * `PType ::= SEQUENCE { ... }` and `P ::= PType`, ITU-T X.680 clause 16.1), with everything that belongs to the type:
 * tags, constraints, component lists. Afterwards the caret stands in the name of the new type with the in place rename
 * started, so the final name can be typed right away. As the new type is a type assignment itself, it can be extracted
 * again, any number of times.
 *
 * Offered at any type of an assignment, also inside of it, but not at a structure (`SEQUENCE`, `SET`, `CHOICE`)
 * written out in a value assignment: there the weak warning of the annotator offers the same action
 * ([AsnExtractTypeFix]).
 */
class AsnExtractTypeIntention : PsiElementBaseIntentionAction() {
    /**
     * The label.
     */
    override fun getText(): String = AsnBundle.message("intention.type.extract")

    /**
     * The family name.
     */
    override fun getFamilyName(): String = AsnBundle.message("intention.type.extract.family")

    /**
     * Available inside the type of an assignment that can be extracted and is no structure written out in a value
     * assignment.
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val assignment = AsnExtractTypeSupport.assignmentAt(element) ?: return false
        return AsnExtractTypeSupport.isExtractable(assignment) && !AsnExtractTypeSupport.isInlineStructure(assignment)
    }

    /**
     * Extracts the type, see [AsnExtractTypeSupport.extract].
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        editor ?: return
        val assignment = AsnExtractTypeSupport.assignmentAt(element) ?: return
        AsnExtractTypeSupport.extract(project, editor, assignment)
    }

    /**
     * The action starts the in place rename, so it runs on its own and opens the write action itself.
     */
    override fun startInWriteAction(): Boolean = false

    /**
     * No preview: the in place rename cannot run on a copy of the file.
     */
    override fun generatePreview(project: Project, editor: Editor, file: PsiFile): IntentionPreviewInfo =
        IntentionPreviewInfo.EMPTY
}
