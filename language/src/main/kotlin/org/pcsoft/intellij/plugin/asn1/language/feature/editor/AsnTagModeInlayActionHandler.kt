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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.codeInsight.hints.declarative.InlayActionHandler
import com.intellij.codeInsight.hints.declarative.InlayActionPayload
import com.intellij.codeInsight.hints.declarative.PsiPointerInlayActionPayload
import com.intellij.codeInsight.intention.PsiElementBaseIntentionAction
import com.intellij.openapi.Disposable
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.event.EditorMouseEvent
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.openapi.util.Disposer
import com.intellij.psi.PsiElement
import com.intellij.ui.awt.RelativePoint
import org.jetbrains.annotations.TestOnly
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnSetTagDefaultAutomaticIntention
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnSetTagDefaultExplicitIntention
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnSetTagDefaultImplicitIntention
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagEditing
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnToggleTagModeIntention

/**
 * Handles a click on a hint of [AsnTagModeInlayHintsProvider]: offers the intentions available at the element the
 * hint belongs to in a popup and runs the chosen one, exactly as from the intention menu. Behind the `]` of a tag this
 * is [AsnToggleTagModeIntention]; in a module header without tag default these are the intentions setting
 * `EXPLICIT`, `IMPLICIT` and `AUTOMATIC TAGS`, including the dialog about the meaning of the tags.
 */
class AsnTagModeInlayActionHandler : InlayActionHandler {
    /**
     * Offers the intentions at the element of [payload] at the position of the mouse.
     */
    override fun handleClick(e: EditorMouseEvent, payload: InlayActionPayload) {
        click(e.editor, payload, RelativePoint(e.mouseEvent))
    }

    companion object {
        /** The id the clickable hints of [AsnTagModeInlayHintsProvider] are registered with. */
        const val HANDLER_ID: String = "asn1.tag.modes.click"

        private var testChoice: ((List<PsiElementBaseIntentionAction>) -> PsiElementBaseIntentionAction?)? = null

        /**
         * The intentions a click on a hint at [element] offers: the ones of the mode of a tag and of the tag default
         * of a module that are available at [element], in this order. Fresh instances, so the text each one gets in
         * `isAvailable` stays its own.
         */
        fun actionsFor(project: Project, editor: Editor, element: PsiElement): List<PsiElementBaseIntentionAction> {
            if (!element.isValid) return emptyList()
            val candidates = listOf(
                AsnToggleTagModeIntention(),
                AsnSetTagDefaultExplicitIntention(),
                AsnSetTagDefaultImplicitIntention(),
                AsnSetTagDefaultAutomaticIntention(),
            )
            return candidates.filter { it.isAvailable(project, editor, element) }
        }

        /**
         * Offers the intentions at the element of [payload] in [editor] in a popup at [point] and runs the chosen
         * one. Nothing happens if the element is gone or no intention is available.
         */
        fun click(editor: Editor, payload: InlayActionPayload, point: RelativePoint) {
            val project = editor.project ?: return
            val element = (payload as? PsiPointerInlayActionPayload)?.pointer?.element ?: return
            val actions = actionsFor(project, editor, element)
            if (actions.isEmpty()) return
            choose(actions, titleFor(element), point) { action -> run(project, editor, element, action) }
        }

        /**
         * Runs [action] at [element] like the intention menu does: in a write command if it starts in a write action,
         * otherwise on its own (e.g. to show a dialog first). Nothing happens if it is no longer available.
         */
        fun run(project: Project, editor: Editor, element: PsiElement, action: PsiElementBaseIntentionAction) {
            if (!element.isValid || !action.isAvailable(project, editor, element)) return
            if (action.startInWriteAction()) {
                WriteCommandAction.runWriteCommandAction(project, action.text, null, {
                    action.invoke(project, editor, element)
                }, element.containingFile)
            } else {
                action.invoke(project, editor, element)
            }
        }

        /**
         * Lets [choice] pick from the offered intentions instead of the popup until [disposable] is disposed; `null`
         * stands for closing the popup without a choice.
         */
        @TestOnly
        fun chooseInTests(
            disposable: Disposable,
            choice: (List<PsiElementBaseIntentionAction>) -> PsiElementBaseIntentionAction?,
        ) {
            testChoice = choice
            Disposer.register(disposable) { testChoice = null }
        }

        private fun titleFor(element: PsiElement): String = if (AsnTagEditing.tagAt(element) != null) {
            AsnBundle.message("inlay.tag-modes.popup.tag")
        } else {
            AsnBundle.message("inlay.tag-modes.popup.module")
        }

        private fun choose(
            actions: List<PsiElementBaseIntentionAction>,
            title: String,
            point: RelativePoint,
            onChosen: (PsiElementBaseIntentionAction) -> Unit,
        ) {
            testChoice?.let { choice ->
                choice(actions)?.let(onChosen)
                return
            }
            val step = object : BaseListPopupStep<PsiElementBaseIntentionAction>(title, actions) {
                override fun getTextFor(value: PsiElementBaseIntentionAction): String = value.text

                override fun onChosen(selectedValue: PsiElementBaseIntentionAction, finalChoice: Boolean): PopupStep<*>? =
                    doFinalStep { onChosen(selectedValue) }
            }
            JBPopupFactory.getInstance().createListPopup(step).show(point)
        }
    }
}
