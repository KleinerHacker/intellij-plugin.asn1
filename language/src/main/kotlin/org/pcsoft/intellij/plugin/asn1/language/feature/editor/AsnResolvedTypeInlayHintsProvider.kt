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
import com.intellij.codeInsight.hints.declarative.InlayHintsCollector
import com.intellij.codeInsight.hints.declarative.InlayHintsProvider
import com.intellij.codeInsight.hints.declarative.InlayTreeSink
import com.intellij.codeInsight.hints.declarative.InlineInlayPosition
import com.intellij.codeInsight.hints.declarative.SharedBypassCollector
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeStatus
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Shows behind a type reference of a type assignment the type it stands for, as declarative inlay hints, switchable
 * under Settings | Editor | Inlay Hints. It applies to the type of the assignment itself and to every type inside of
 * it (components, elements of collections).
 *
 * - A reference whose chain ends in a builtin type or a structure shows that type, e.g. `Level`‹`(INTEGER)`›.
 * - A chain that ends in an open type (X.681 clause 14.2) shows the class field, e.g.
 *   `Alias`‹`(OPERATION.&Argument)`›.
 * - A field with a type of its own (`OPERATION.&code`) shows that type, e.g. ‹`(INTEGER)`›.
 *
 * There is no hint where the text says it already (a builtin type, an open type written as class field) and none where
 * the chain cannot be followed (unresolved name, cycle, unknown class or field, incomplete text).
 */
class AsnResolvedTypeInlayHintsProvider : InlayHintsProvider {
    /**
     * A collector adding the hints of each element ([hintsOf]).
     */
    override fun createCollector(file: PsiFile, editor: Editor): InlayHintsCollector = Collector()

    private class Collector : SharedBypassCollector {
        override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
            for (hint in hintsOf(element)) {
                sink.addPresentation(
                    InlineInlayPosition(hint.offset, true),
                    tooltip = hint.tooltip,
                    hintFormat = HintFormat.default,
                ) {
                    text(hint.text)
                }
            }
        }
    }

    companion object {
        /** The id of this provider, also the folder of its preview (`inlayProviders/asn1.resolved.types`). */
        const val PROVIDER_ID: String = "asn1.resolved.types"

        /**
         * The hint of [element] if it is a type notation inside a type assignment that refers to a type (a type name or
         * a class field) whose end is not written there; empty for every other element.
         */
        fun hintsOf(element: PsiElement): List<AsnResolvedTypeHint> {
            val node = element.node ?: return emptyList()
            if (node.elementType != AsnTypes.TYPE_NOTATION) return emptyList()
            val written = AsnTypeResolver.definedTypeOf(element)
                ?: node.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi
                ?: return emptyList()
            PsiTreeUtil.findFirstParent(element) { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }
                ?: return emptyList()
            val resolved = AsnTypeResolver.resolve(element)
            if (resolved.status != AsnTypeStatus.RESOLVED || resolved.target === element) return emptyList()
            val type = typeNameOf(resolved.target) ?: return emptyList()
            return listOf(
                AsnResolvedTypeHint(
                    written.textRange.endOffset,
                    text = "($type)",
                    tooltip = AsnBundle.message("inlay.resolved-types.tooltip"),
                ),
            )
        }

        /**
         * How the type at the end of a chain is named: the class field of an open type, otherwise the phrase of the
         * builtin type; `null` if it is neither.
         */
        private fun typeNameOf(typeNotation: PsiElement): String? {
            if (!AsnObjectClassFieldSupport.isOpenType(typeNotation)) {
                return AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation))?.phrase
            }
            val fieldType = typeNotation.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi ?: return null
            return PsiTreeUtil.collectElements(fieldType) {
                it.firstChild == null && it !is PsiWhiteSpace && it !is PsiComment
            }.joinToString("") { it.text }
        }
    }
}
