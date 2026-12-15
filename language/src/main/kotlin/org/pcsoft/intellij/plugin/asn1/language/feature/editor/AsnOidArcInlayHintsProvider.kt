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
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjIdSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService

/**
 * Completes the arcs of an object identifier that are written in short form, as declarative inlay hints, switched on
 * and off together under Settings | Editor | Inlay Hints. They apply to the identifier of a module header and to the
 * value of an `OBJECT IDENTIFIER`, with the arcs the registry knows ([AsnOidRegistryService]):
 *
 * - behind an arc with a name only, its number, e.g. `iso`‹`(1)`›.
 * - around an arc with a number only, its name, e.g. ‹`iso(`›`1`‹`)`›.
 *
 * An arc written as `name(number)` gets no hint. Neither does an arc the registry does not know at its position (the
 * name, the number or one of the arcs in front of it), an arc that refers to a value assignment, nor any arc of an
 * object identifier that is incomplete, contains a syntax error or is a `RELATIVE-OID`.
 */
class AsnOidArcInlayHintsProvider : InlayHintsProvider {
    /**
     * A collector adding the hints of each element ([hintsOf]).
     */
    override fun createCollector(file: PsiFile, editor: Editor): InlayHintsCollector = Collector()

    private class Collector : SharedBypassCollector {
        override fun collectFromElement(element: PsiElement, sink: InlayTreeSink) {
            for (hint in hintsOf(element)) {
                sink.addPresentation(
                    InlineInlayPosition(hint.offset, hint.relatedToPrevious),
                    tooltip = hint.tooltip,
                    hintFormat = HintFormat.default,
                ) {
                    text(hint.text)
                }
            }
        }
    }

    /**
     * The way an arc is written in the code: [name] and/or [number], the leaf of the first and of the second form,
     * `null` if the arc does not have it.
     */
    private class WrittenArc(val name: PsiElement?, val number: PsiElement?)

    companion object {
        /** The id of this provider, also the folder of its preview (`inlayProviders/asn1.oid.arcs`). */
        const val PROVIDER_ID: String = "asn1.oid.arcs"

        /**
         * The hints [element] gets: for a component of a definitive identifier (module header) or of
         * an object identifier value that has a name only, the number; one that has a number only, the name before
         * and the closing parenthesis behind it. Empty for every other element and wherever the registry does not
         * know the arc.
         */
        fun hintsOf(element: PsiElement): List<AsnOidArcHint> {
            val type = element.node?.elementType
            if (type != AsnTypes.DEFINITIVE_OBJ_ID_COMPONENT && type != AsnTypes.OBJ_ID_COMPONENTS) return emptyList()
            val container = element.parent ?: return emptyList()
            val containerType = container.node?.elementType
            if (containerType != AsnTypes.DEFINITIVE_IDENTIFIER && containerType != AsnTypes.OBJECT_IDENTIFIER_VALUE) return emptyList()
            val isValue = containerType == AsnTypes.OBJECT_IDENTIFIER_VALUE
            if (PsiTreeUtil.hasErrorElements(container)) return emptyList()
            val openBrace = container.node?.findChildByType(AsnTypes.LBRACE)?.psi ?: return emptyList()
            if (container.node?.findChildByType(AsnTypes.RBRACE) == null) return emptyList()
            if (isValue && !AsnObjIdSupport.isObjectIdentifierValueAt(openBrace)) return emptyList()

            val written = writtenArcOf(element, isValue) ?: return emptyList()
            if (written.name != null && written.number != null) return emptyList()
            val path = pathBefore(element, container, isValue) ?: return emptyList()
            val registry = service<AsnOidRegistryService>().registry

            val name = written.name
            if (name != null) {
                val node = registry.resolve(path + name.text) ?: return emptyList()
                return listOf(
                    AsnOidArcHint(
                        name.textRange.endOffset,
                        relatedToPrevious = true,
                        text = "(${node.number})",
                        tooltip = AsnBundle.message("inlay.oid-arcs.tooltip.names", node.name, node.number.toString()),
                    ),
                )
            }
            val number = written.number ?: return emptyList()
            val node = registry.resolve(path + number.text) ?: return emptyList()
            val tooltip = AsnBundle.message("inlay.oid-arcs.tooltip.numbers", node.name, node.number.toString())
            return listOf(
                AsnOidArcHint(number.textRange.startOffset, relatedToPrevious = false, text = "${node.name}(", tooltip = tooltip),
                AsnOidArcHint(number.textRange.endOffset, relatedToPrevious = true, text = ")", tooltip = tooltip),
            )
        }

        /**
         * The arcs in front of [component] as the keys the registry resolves (the number if there is one, otherwise the
         * name), `null` if one of them cannot be resolved without the registry: it refers to a value assignment or is
         * not written as a name, a number or a name with number.
         */
        private fun pathBefore(component: PsiElement, container: PsiElement, isValue: Boolean): List<String>? {
            val path = ArrayList<String>()
            var sibling = container.firstChild
            while (sibling != null && sibling != component) {
                val type = sibling.node?.elementType
                if (type == AsnTypes.DEFINITIVE_OBJ_ID_COMPONENT || type == AsnTypes.OBJ_ID_COMPONENTS) {
                    val written = writtenArcOf(sibling, isValue) ?: return null
                    path.add((written.number ?: written.name ?: return null).text)
                }
                sibling = sibling.nextSibling
            }
            return path
        }

        /**
         * How [component] is written, `null` if it is not a name, a number or a name with number, or if its name
         * refers to a value assignment of the module ([isValue] only, a module header has none).
         */
        private fun writtenArcOf(component: PsiElement, isValue: Boolean): WrittenArc? {
            val leaves = ArrayList<PsiElement>()
            collectLeaves(component, leaves)
            val tokens = leaves.filter { it.node?.elementType == AsnTypes.IDENTIFIER || it.node?.elementType == AsnTypes.NUMBER }
            val first = tokens.getOrNull(0) ?: return null
            val second = tokens.getOrNull(1)
            if (tokens.size > 2) return null
            val firstIsName = first.node?.elementType == AsnTypes.IDENTIFIER
            if (firstIsName && isValue && refersToValueAssignment(component, first.text)) return null
            return when {
                !firstIsName && second == null -> WrittenArc(null, first)
                firstIsName && second == null -> WrittenArc(first, null)
                firstIsName && second?.node?.elementType == AsnTypes.NUMBER -> WrittenArc(first, second)
                else -> null
            }
        }

        private fun refersToValueAssignment(component: PsiElement, name: String): Boolean {
            val moduleBody = AsnDefinedValueSupport.ownerModuleBody(component) ?: return false
            return AsnDefinedValueSupport.valueAssignmentByName(moduleBody, name) != null
        }

        private fun collectLeaves(element: PsiElement, into: MutableList<PsiElement>) {
            var child = element.firstChild
            if (child == null) {
                if (element !is PsiWhiteSpace && element !is PsiComment) into.add(element)
                return
            }
            while (child != null) {
                collectLeaves(child, into)
                child = child.nextSibling
            }
        }
    }
}
