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

import com.intellij.codeInspection.LocalInspectionTool
import com.intellij.codeInspection.ProblemHighlightType
import com.intellij.codeInspection.ProblemsHolder
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiElementVisitor
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Greys out tagging that only repeats what applies anyway (ITU-T X.680 (07/2002) clauses 12.2 and 30.6), each with a
 * quickfix that removes it:
 * * `EXPLICIT` behind a tag in a module with `EXPLICIT TAGS` or without a tag default, and in front of an untagged
 *   `CHOICE` in every module ([AsnRemoveTagModeFix]),
 * * `IMPLICIT` behind a tag in a module with `IMPLICIT TAGS` or `AUTOMATIC TAGS`, unless an untagged `CHOICE` follows
 *   (that is an error, reported by `AsnTagAnnotator`) ([AsnRemoveTagModeFix]),
 * * the tag default `EXPLICIT TAGS` of a module header, which is the tag default of a module without one
 *   ([AsnRemoveTagDefaultFix]).
 */
class AsnRedundantTagModeInspection : LocalInspectionTool() {
    /**
     * Checks every `tag` and every `tagDefault` of the file.
     */
    override fun buildVisitor(holder: ProblemsHolder, isOnTheFly: Boolean): PsiElementVisitor =
        object : PsiElementVisitor() {
            override fun visitElement(element: PsiElement) {
                when (element.node?.elementType) {
                    AsnTypes.TAG -> checkTag(element, holder)
                    AsnTypes.TAG_DEFAULT -> checkTagDefault(element, holder)
                }
            }
        }

    private fun checkTag(tag: PsiElement, holder: ProblemsHolder) {
        if (!AsnTagSupport.isModeRedundant(tag)) return
        val modeToken = AsnTagSupport.modeTokenOf(tag) ?: return
        holder.registerProblem(
            modeToken,
            AsnBundle.message("inspection.tag.redundant-mode.problem", modeToken.text),
            ProblemHighlightType.LIKE_UNUSED_SYMBOL,
            AsnRemoveTagModeFix(modeToken),
        )
    }

    private fun checkTagDefault(tagDefault: PsiElement, holder: ProblemsHolder) {
        if (AsnTagSupport.tagDefaultOfElement(tagDefault) != AsnTagDefault.EXPLICIT) return
        holder.registerProblem(
            tagDefault,
            AsnBundle.message("inspection.tag.redundant-default.problem"),
            ProblemHighlightType.LIKE_UNUSED_SYMBOL,
            AsnRemoveTagDefaultFix(tagDefault),
        )
    }
}
