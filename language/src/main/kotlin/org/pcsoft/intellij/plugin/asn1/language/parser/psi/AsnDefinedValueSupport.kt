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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Null-safe PSI queries around value assignments and references to them (X.680 clause 13.9, `DefinedValue`).
 * Works on incomplete trees: every query answers `null` or an empty list instead of failing when the expected
 * structure is not there.
 */
object AsnDefinedValueSupport {
    /**
     * The `moduleBody` of the module that [element] is written in, or `null` if [element] is not inside a module.
     */
    fun ownerModuleBody(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null && current.node?.elementType != AsnTypes.MODULE_DEFINITION) {
            current = current.parent
        }
        return current?.node?.findChildByType(AsnTypes.MODULE_BODY)?.psi
    }

    /**
     * Every `valueAssignment` declared directly inside [moduleBody], in order.
     */
    fun valueAssignmentsOf(moduleBody: PsiElement): List<PsiElement> =
        moduleBody.children.filter { it.node?.elementType == AsnTypes.VALUE_ASSIGNMENT }

    /**
     * The declared name of [valueAssignment] (its leading `IDENTIFIER`), or `null` if it is missing (incomplete
     * input).
     */
    fun nameOf(valueAssignment: PsiElement): String? =
        valueAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * The `valueAssignment` declared inside [moduleBody] whose name equals [name], or `null` if there is none.
     */
    fun valueAssignmentByName(moduleBody: PsiElement, name: String): PsiElement? =
        valueAssignmentsOf(moduleBody).firstOrNull { nameOf(it) == name }

    /**
     * Whether [valueAssignment]'s declared type is the builtin type `INTEGER`, also through a chain of type
     * assignments (X.680 clauses 19.5/22.3/32.3 require the value a `DefinedValue` denotes to be of type `INTEGER`).
     */
    fun isInteger(valueAssignment: PsiElement): Boolean {
        val typeNotation = valueAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return false
        return AsnTypeResolver.builtinTypeOf(typeNotation) == AsnBuiltinType.INTEGER
    }
}
