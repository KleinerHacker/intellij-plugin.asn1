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

import com.intellij.codeInsight.intention.IntentionAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Removes an unused declaration - a `valueAssignment`, `typeAssignment`, `namedBit`, `enumerationItem` or
 * `componentType` that the annotator found to have no usage site referencing it. [declaration] sits either directly
 * in a `moduleBody` (`valueAssignment`/`typeAssignment`, no separator between assignments) or in a comma separated
 * sibling list (`namedBit`,
 * `enumerationItem`, `componentType`); either way, the nearest comma next to it, if any, is removed along with
 * it, so no dangling or doubled comma is left behind. Works on incomplete trees: an invalid [declaration] (e.g.
 * already changed by another write) simply makes the fix unavailable instead of failing.
 */
class AsnRemoveUnusedDeclarationFix(private val declaration: PsiElement) : IntentionAction {
    /**
     * The quickfix label, shown in the intention popup.
     */
    override fun getText(): String = AsnBundle.message("quickfix.declaration.remove-unused")

    /**
     * The intention family name, identical to [getText] since this fix has no further grouping.
     */
    override fun getFamilyName(): String = text

    /**
     * Available as long as [declaration] is still part of a valid tree and an [editor] is given to delete from.
     */
    override fun isAvailable(project: Project, editor: Editor?, file: PsiFile?): Boolean =
        declaration.isValid && editor != null

    /**
     * Deletes [declaration], together with whichever neighboring comma, if any, separated it from the rest of
     * its sibling list: the one following it if there is a next sibling, the one preceding it if it was the last
     * one, or none at all if it is the only entry (or sits directly in a `moduleBody`, which has no separator).
     * Either way, the whitespace gap that would otherwise be left dangling between the two tokens the deleted
     * span used to sit between is consumed along with it, so no doubled whitespace is left behind.
     */
    override fun invoke(project: Project, editor: Editor?, file: PsiFile?) {
        val document = editor?.document ?: return
        val next = PsiTreeUtil.skipWhitespacesAndCommentsForward(declaration)
        val prev = PsiTreeUtil.skipWhitespacesAndCommentsBackward(declaration)
        val range = when {
            next != null && next.node?.elementType == AsnTypes.COMMA -> {
                val afterComma = PsiTreeUtil.skipWhitespacesAndCommentsForward(next)
                val end = afterComma?.textRange?.startOffset ?: next.textRange.endOffset
                declaration.textRange.startOffset to end
            }
            prev != null && prev.node?.elementType == AsnTypes.COMMA ->
                prev.textRange.startOffset to declaration.textRange.endOffset
            else -> {
                val end = next?.textRange?.startOffset ?: declaration.textRange.endOffset
                declaration.textRange.startOffset to end
            }
        }
        document.deleteString(range.first, range.second)
        PsiDocumentManager.getInstance(project).commitDocument(document)
    }

    /**
     * Runs inside a write action, like every intention action that mutates the document.
     */
    override fun startInWriteAction(): Boolean = true
}
