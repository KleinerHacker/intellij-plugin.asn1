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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.components.service
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnObjectIdentifierSupport
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnOidArc
import org.pcsoft.intellij.plugin.asn1.language.feature.editor.AsnOidArcField
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Marks the parts of an object identifier that break the rules of ITU-T X.660 and X.680 clause 32 as errors, right
 * at the name or the number that is wrong: the identifier of a module header and the value of an `OBJECT IDENTIFIER`.
 * Checked are the form of names and numbers, the first arc (`itu-t(0)`, `iso(1)` or `joint-iso-itu-t(2)`), the second
 * arc below the first two (0 to 39) and names or numbers that contradict the well-known arcs of the registry
 * ([AsnObjectIdentifierSupport.fieldErrors], the same rules as the object identifier editor).
 *
 * An arc without error that the registry does not know at its position, although it knows other arcs there (e.g.
 * `{ 1 30 }`, [AsnObjectIdentifierSupport.isUnknownArc]), is marked as weak warning: it may be correct, since the
 * registry is incomplete, but it may also be a mistake.
 *
 * Nothing is checked while the object identifier is incomplete (a parser error inside the braces or no closing
 * brace), for a `RELATIVE-OID` and for an object identifier value whose type is not known to be `OBJECT IDENTIFIER`.
 * An arc that refers to a value assignment of the module (e.g. `{ base 5 }`) cannot be resolved to a number, so it and
 * everything behind it stay unchecked.
 */
class AsnObjectIdentifierAnnotator : Annotator, DumbAware {
    /**
     * An arc as written in the code: the [arc] and the elements it consists of.
     *
     * @property component The whole arc.
     * @property name The element of the name, `null` if the arc has none.
     * @property number The element of the number, `null` if the arc has none.
     * @property dynamic Whether the arc refers to a value assignment, so its number is not known.
     */
    private class WrittenArc(
        val arc: AsnOidArc,
        val component: PsiElement,
        val name: PsiElement?,
        val number: PsiElement?,
        val dynamic: Boolean,
    )

    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        val type = element.node?.elementType
        if (type != AsnTypes.DEFINITIVE_IDENTIFIER && type != AsnTypes.OBJECT_IDENTIFIER_VALUE) return
        if (PsiTreeUtil.hasErrorElements(element)) return
        // Without the closing brace the object identifier is still being typed.
        if (element.node?.findChildByType(AsnTypes.RBRACE) == null) return
        if (type == AsnTypes.OBJECT_IDENTIFIER_VALUE && !isObjectIdentifierValue(element)) return

        val written = element.children
            .filter { it.node?.elementType == AsnTypes.DEFINITIVE_OBJ_ID_COMPONENT || it.node?.elementType == AsnTypes.OBJ_ID_COMPONENTS }
            .map { writtenArcOf(it, type == AsnTypes.OBJECT_IDENTIFIER_VALUE) ?: return }
            .takeWhile { !it.dynamic }
        if (written.isEmpty()) return

        val registry = service<AsnOidRegistryService>().registry
        val arcs = written.map { it.arc }
        val errors = AsnObjectIdentifierSupport.fieldErrors(registry, arcs)
        for ((index, error) in errors.withIndex()) {
            val arc = written[index]
            if (error == null) {
                if (AsnObjectIdentifierSupport.isUnknownArc(registry, arcs.subList(0, index), arc.arc)) {
                    holder.newAnnotation(HighlightSeverity.WEAK_WARNING, AsnBundle.message("annotator.oid.arc-unknown", arc.arc.text))
                        .range(arc.component)
                        .create()
                }
                continue
            }
            val target = (if (error.field == AsnOidArcField.NAME) arc.name else arc.number) ?: arc.name ?: arc.number ?: arc.component
            // A leading zero is already reported for every number by the general number check.
            if (error.message == AsnBundle.message("oid.error.number") && target.text.length > 1 && target.text.startsWith('0')) continue
            holder.newAnnotation(HighlightSeverity.ERROR, error.message).range(target).create()
        }
    }

    /**
     * Whether [value] is written where an `OBJECT IDENTIFIER` is declared. A `RELATIVE-OID` and an unknown type are
     * excluded: the braces of an unknown type may only look like an object identifier.
     */
    private fun isObjectIdentifierValue(value: PsiElement): Boolean {
        val openBrace = value.node?.findChildByType(AsnTypes.LBRACE)?.psi ?: return false
        return AsnExpectedTypeScanner.typeOfValueAt(AsnPrecedingTokens.of(openBrace))?.builtinType == AsnBuiltinType.OBJECT_IDENTIFIER
    }

    /**
     * The arc [component] stands for, `null` if it does not have the form of a name, a number or a name with number.
     * In an object identifier value ([isValue]) a name that is declared as value assignment of the module, or a number
     * given as such a name, is a dynamic arc.
     */
    private fun writtenArcOf(component: PsiElement, isValue: Boolean): WrittenArc? {
        val leaves = ArrayList<PsiElement>()
        collectLeaves(component, leaves)
        val tokens = leaves.filter { it.node?.elementType == AsnTypes.IDENTIFIER || it.node?.elementType == AsnTypes.NUMBER }
        val moduleBody = if (isValue) AsnDefinedValueSupport.ownerModuleBody(component) else null
        fun isValueAssignment(name: String) = moduleBody != null && AsnDefinedValueSupport.valueAssignmentByName(moduleBody, name) != null

        val first = tokens.getOrNull(0) ?: return null
        val second = tokens.getOrNull(1)
        if (tokens.size > 2) return null
        return when {
            first.node?.elementType == AsnTypes.NUMBER && second == null ->
                WrittenArc(AsnOidArc(number = first.text), component, null, first, false)

            first.node?.elementType == AsnTypes.IDENTIFIER && second == null ->
                WrittenArc(AsnOidArc(name = first.text), component, first, null, isValueAssignment(first.text))

            first.node?.elementType == AsnTypes.IDENTIFIER && second?.node?.elementType == AsnTypes.NUMBER ->
                WrittenArc(AsnOidArc(first.text, second.text), component, first, second, false)

            first.node?.elementType == AsnTypes.IDENTIFIER && second?.node?.elementType == AsnTypes.IDENTIFIER ->
                WrittenArc(AsnOidArc(first.text), component, first, second, true)

            else -> null
        }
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
