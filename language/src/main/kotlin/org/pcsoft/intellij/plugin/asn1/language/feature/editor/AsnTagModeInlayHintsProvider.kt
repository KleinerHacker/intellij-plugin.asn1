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

import com.intellij.codeInsight.hints.declarative.HintFormat
import com.intellij.codeInsight.hints.declarative.InlayActionData
import com.intellij.codeInsight.hints.declarative.InlayHintsCollector
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider
import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.codeInsight.hints.declarative.InlineInlayPosition
import com.intellij.codeInsight.hints.declarative.PsiPointerInlayActionPayload
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPointerManager
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnTagEditing
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault

/**
 * Shows how tags are tagged where the text does not say it (ITU-T X.680 (07/2002) clauses 12, 24.2, 28.2 and 30.6),
 * as declarative inlay hints with one option each, switchable under Settings | Editor | Inlay Hints:
 *
 * - [OPTION_WRITTEN]: behind the `]` of a tag without `IMPLICIT`/`EXPLICIT`, the mode it has by the tag default of
 *   its module ([AsnTagSupport.impliedModeOf]).
 * - [OPTION_AUTOMATIC]: in front of the type of every component of an automatically tagged list, the tag automatic
 *   tagging gives it, e.g. `[0] IMPLICIT` ([AsnTagSupport.automaticTagsOf]).
 * - [OPTION_MODULE]: in the header of a module without tag default, the one that applies, `EXPLICIT TAGS`.
 *
 * The hints of [OPTION_WRITTEN] and [OPTION_MODULE] can be clicked when an intention to change the mode or the tag
 * default is available; [AsnTagModeInlayActionHandler] offers them. Only parsed text gets hints: an incomplete tag,
 * type or module header simply gets none.
 */
class AsnTagModeInlayHintsProvider : InlayHintsProvider {
    /**
     * A collector adding the hints of each element of [file] in [editor] ([hintsOf]) while their option is on.
     */
    override fun createCollector(file: PsiFile, editor: Editor): InlayHintsCollector = Collector(editor)

    private class Collector(private val editor: Editor) : SharedBypassCollector {
        override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
            for (hint in hintsOf(element, editor)) {
                sink.whenOptionEnabled(hint.option) { add(hint, sink) }
            }
        }

        private fun add(hint: AsnTagModeHint, sink: InlayTreeSink) {
            sink.addPresentation(
                InlineInlayPosition(hint.offset, hint.relatedToPrevious),
                tooltip = hint.tooltip,
                hintFormat = HintFormat.default,
            ) {
                val target = hint.clickTarget
                if (target != null) {
                    val payload = PsiPointerInlayActionPayload(SmartPointerManager.createPointer(target))
                    text(hint.text, InlayActionData(payload, AsnTagModeInlayActionHandler.HANDLER_ID))
                } else {
                    text(hint.text)
                }
            }
        }
    }

    companion object {
        /** The id of this provider, also the folder of its previews (`inlayProviders/asn1.tag.modes`). */
        const val PROVIDER_ID: String = "asn1.tag.modes"

        /** The option for the modes of written tags without `IMPLICIT`/`EXPLICIT`. */
        const val OPTION_WRITTEN: String = "written"

        /** The option for the tags of automatically tagged component lists. */
        const val OPTION_AUTOMATIC: String = "automatic"

        /** The option for the tag default of a module header without one. */
        const val OPTION_MODULE: String = "module"

        /**
         * The hints [element] gets, of every option: the mode of a `tag` without one, the automatic tags of a
         * `componentTypeList` and the tag default of a `moduleDefinition` without one. A hint is clickable if an
         * intention is available at its element in [editor] ([AsnTagModeInlayActionHandler.actionsFor]).
         */
        fun hintsOf(element: PsiElement, editor: Editor): List<AsnTagModeHint> = when (element.node?.elementType) {
            AsnTypes.TAG -> listOfNotNull(writtenTagHintOf(element, editor))
            AsnTypes.COMPONENT_TYPE_LIST -> automaticTagHintsOf(element)
            AsnTypes.MODULE_DEFINITION -> listOfNotNull(tagDefaultHintOf(element, editor))
            else -> emptyList()
        }

        private fun writtenTagHintOf(tag: PsiElement, editor: Editor): AsnTagModeHint? {
            if (AsnTagSupport.writtenModeOf(tag) != null) return null
            val closing = AsnTagEditing.closingBracketOf(tag) ?: return null
            return AsnTagModeHint(
                OPTION_WRITTEN,
                closing.textRange.endOffset,
                relatedToPrevious = true,
                text = AsnTagSupport.impliedModeOf(tag).keyword,
                tooltip = AsnBundle.message("inlay.tag-modes.tooltip.written"),
                clickTarget = closing.takeIf { isClickable(it, editor) },
            )
        }

        private fun automaticTagHintsOf(list: PsiElement): List<AsnTagModeHint> =
            AsnTagSupport.automaticTagsOf(list).map { tag ->
                AsnTagModeHint(
                    OPTION_AUTOMATIC,
                    tag.typeNotation.textRange.startOffset,
                    relatedToPrevious = false,
                    text = tag.text,
                    tooltip = AsnBundle.message("inlay.tag-modes.tooltip.automatic"),
                    clickTarget = null,
                )
            }

        private fun tagDefaultHintOf(module: PsiElement, editor: Editor): AsnTagModeHint? {
            if (AsnTagSupport.tagDefaultElementOf(module) != null) return null
            val anchor = AsnTagSupport.tagDefaultAnchorOf(module) ?: return null
            return AsnTagModeHint(
                OPTION_MODULE,
                anchor.textRange.endOffset,
                relatedToPrevious = true,
                text = AsnTagDefault.effective(null).phrase,
                tooltip = AsnBundle.message("inlay.tag-modes.tooltip.module"),
                clickTarget = anchor.takeIf { isClickable(it, editor) },
            )
        }

        private fun isClickable(element: PsiElement, editor: Editor): Boolean {
            val project = editor.project ?: return false
            return AsnTagModeInlayActionHandler.actionsFor(project, editor, element).isNotEmpty()
        }
    }
}
