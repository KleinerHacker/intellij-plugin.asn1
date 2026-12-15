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

/**
 * Null-safe PSI queries around type assignments and references to them (X.680 clause 16.1, `TypeAssignment`). Works
 * on incomplete trees: every query answers `null` or an empty list instead of failing when the expected structure is
 * not there.
 */
object AsnTypeAssignmentSupport {
    /**
     * Every `typeAssignment` declared directly inside [moduleBody], in order.
     */
    fun typeAssignmentsOf(moduleBody: PsiElement): List<PsiElement> =
        moduleBody.children.filter { it.node?.elementType == AsnTypes.TYPE_ASSIGNMENT }

    /**
     * The declared name of [typeAssignment] (its leading `UPPER_REFERENCE`), or `null` if it is missing (incomplete
     * input).
     */
    fun nameOf(typeAssignment: PsiElement): String? =
        typeAssignment.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.psi?.text

    /**
     * The `typeAssignment` declared inside [moduleBody] whose name equals [name], or `null` if there is none. With
     * duplicate names the first one wins, the others are reported by the annotator.
     */
    fun typeAssignmentByName(moduleBody: PsiElement, name: String): PsiElement? =
        typeAssignmentsOf(moduleBody).firstOrNull { nameOf(it) == name }

    /**
     * The `typeNotation` [typeAssignment] assigns, or `null` if it is missing (incomplete input).
     */
    fun typeNotationOf(typeAssignment: PsiElement): PsiElement? =
        typeAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi

    /**
     * The `typeAssignment` the `definedType` [definedType] refers to: the one of its name in the same module.
     */
    fun targetOf(definedType: PsiElement): PsiElement? {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(definedType) ?: return null
        return typeAssignmentByName(moduleBody, definedType.text)
    }
}
