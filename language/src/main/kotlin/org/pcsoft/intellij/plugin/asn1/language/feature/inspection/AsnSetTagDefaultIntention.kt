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
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiDocumentManager
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.AsnFileType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Sets the tag default of the module whose header the caret is in to [target] (ITU-T X.680 (07/2002) clause 12.1),
 * or removes it if [target] is `null`. A written tag default is replaced, a missing one is inserted behind
 * `DEFINITIONS` or behind the encoding reference default, as the order of the header requires.
 *
 * If the change touches the meaning of the tags of the module ([AsnTagDefaultAnalysis.needsDecision]), the
 * [AsnTagDefaultChangeDialog] asks whether their meaning is kept ([AsnTagDefaultRewriter]) or only the tag default
 * changes; otherwise only the tag default changes. All edits are one undoable command. One subclass per target, each
 * offered only if the module does not have that tag default yet.
 *
 * @property target The tag default the module gets, `null` to remove it.
 */
abstract class AsnSetTagDefaultIntention(private val target: AsnTagDefault?) : PsiElementBaseIntentionAction() {
    /**
     * The label, naming the target tag default.
     */
    override fun getText(): String = if (target == null) {
        AsnBundle.message("intention.tag-default.remove")
    } else {
        AsnBundle.message("intention.tag-default.set", target.phrase)
    }

    /**
     * The family name shared by every target.
     */
    override fun getFamilyName(): String = AsnBundle.message("intention.tag-default.family")

    /**
     * `false`: the dialog is shown before anything is written, the edits run in a command of their own.
     */
    override fun startInWriteAction(): Boolean = false

    /**
     * Available in the header of a module with `DEFINITIONS` whose tag default differs from [target].
     */
    override fun isAvailable(project: Project, editor: Editor?, element: PsiElement): Boolean {
        val module = headerModuleAt(element) ?: return false
        if (module.node?.findChildByType(AsnTypes.DEFINITIONS) == null) return false
        val tagDefault = AsnTagSupport.tagDefaultElementOf(module)
        if (tagDefault == null) return target != null
        return AsnTagSupport.tagDefaultOfElement(tagDefault) != target
    }

    /**
     * Works out the change, asks the user if it touches the meaning of the tags, and applies the chosen edits.
     */
    override fun invoke(project: Project, editor: Editor?, element: PsiElement) {
        val document = editor?.document ?: return
        val module = headerModuleAt(element) ?: return
        val analysis = AsnTagDefaultRewriter.analyze(module, target)
        val choice = if (analysis.needsDecision) {
            AsnTagDefaultChangeDialog.ask(project, analysis)
        } else {
            AsnTagDefaultChoice.DEFAULT_ONLY
        }
        val edits = AsnTagDefaultRewriter.editsOf(analysis, choice)
        if (edits.isEmpty()) return
        WriteCommandAction.runWriteCommandAction(project, text, null, {
            AsnTagDefaultRewriter.applyTo(document, edits)
            PsiDocumentManager.getInstance(project).commitDocument(document)
        }, module.containingFile)
    }

    /**
     * The change of the module header alone, without asking.
     */
    override fun generatePreview(project: Project, editor: Editor, psiFile: PsiFile): IntentionPreviewInfo {
        val element = psiFile.findElementAt(editor.caretModel.offset) ?: return IntentionPreviewInfo.EMPTY
        val module = headerModuleAt(element) ?: return IntentionPreviewInfo.EMPTY
        val edit = AsnTagDefaultRewriter.headerEditOf(module, target) ?: return IntentionPreviewInfo.EMPTY
        val text = psiFile.text
        return IntentionPreviewInfo.CustomDiff(AsnFileType, text, AsnTagDefaultRewriter.applyTo(text, listOf(edit)))
    }

    /**
     * The module whose header [element] lies in: inside the module definition, but not inside its body.
     */
    private fun headerModuleAt(element: PsiElement): PsiElement? {
        if (PsiTreeUtil.findFirstParent(element, false) { it.node?.elementType == AsnTypes.MODULE_BODY } != null) {
            return null
        }
        return AsnTagSupport.moduleOf(element)
    }
}

/**
 * [AsnSetTagDefaultIntention] to `EXPLICIT TAGS`.
 */
class AsnSetTagDefaultExplicitIntention : AsnSetTagDefaultIntention(AsnTagDefault.EXPLICIT)

/**
 * [AsnSetTagDefaultIntention] to `IMPLICIT TAGS`.
 */
class AsnSetTagDefaultImplicitIntention : AsnSetTagDefaultIntention(AsnTagDefault.IMPLICIT)

/**
 * [AsnSetTagDefaultIntention] to `AUTOMATIC TAGS`.
 */
class AsnSetTagDefaultAutomaticIntention : AsnSetTagDefaultIntention(AsnTagDefault.AUTOMATIC)

/**
 * [AsnSetTagDefaultIntention] removing the tag default.
 */
class AsnRemoveTagDefaultIntention : AsnSetTagDefaultIntention(null)
