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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagClass

/**
 * Changes the class of the tag at the caret to [target] (ITU-T X.680 (07/2002) clause 30.1), keeping its number and
 * its mode: `[0]` becomes `[APPLICATION 0]` and vice versa. One subclass per class, each offered only for a tag of
 * another class.
 *
 * @property target The class the tag gets.
 */
abstract class AsnSetTagClassIntention(private val target: AsnTagClass) : PsiElementBaseIntentionAction() {
    /**
     * The label, naming the target class.
     */
    override fun getText(): String = if (target == AsnTagClass.CONTEXT_SPECIFIC) {
        AsnBundle.message("intention.tag.class.context-specific")
    } else {
        AsnBundle.message("intention.tag.class", target.keyword.orEmpty())
    }

    /**
     * The family name shared by every target class.
     */
    override fun getFamilyName(): String = AsnBundle.message("intention.tag.class.family")

    /**
     * Available inside a tag with its `[` and its number, whose class is not [target] yet.
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val tag = AsnTagEditing.tagAt(element) ?: return false
        if (AsnTagEditing.openingBracketOf(tag) == null || AsnTagEditing.numberStartOf(tag) == null) return false
        return AsnTagSupport.classOf(tag) != target
    }

    /**
     * Replaces everything between the `[` and the number by the keyword of [target].
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        val document = editor?.document ?: return
        val tag = AsnTagEditing.tagAt(element) ?: return
        val opening = AsnTagEditing.openingBracketOf(tag) ?: return
        val numberStart = AsnTagEditing.numberStartOf(tag) ?: return
        document.replaceString(opening.textRange.endOffset, numberStart, target.keyword?.let { "$it " }.orEmpty())
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }
}

/**
 * [AsnSetTagClassIntention] to the context-specific class: `[APPLICATION 0]` becomes `[0]`.
 */
class AsnSetTagClassContextSpecificIntention : AsnSetTagClassIntention(AsnTagClass.CONTEXT_SPECIFIC)

/**
 * [AsnSetTagClassIntention] to the class `APPLICATION`: `[0]` becomes `[APPLICATION 0]`.
 */
class AsnSetTagClassApplicationIntention : AsnSetTagClassIntention(AsnTagClass.APPLICATION)

/**
 * [AsnSetTagClassIntention] to the class `PRIVATE`: `[0]` becomes `[PRIVATE 0]`.
 */
class AsnSetTagClassPrivateIntention : AsnSetTagClassIntention(AsnTagClass.PRIVATE)

/**
 * [AsnSetTagClassIntention] to the class `UNIVERSAL`: `[0]` becomes `[UNIVERSAL 0]`.
 */
class AsnSetTagClassUniversalIntention : AsnSetTagClassIntention(AsnTagClass.UNIVERSAL)
