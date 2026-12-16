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
import com.intellij.psi.tree.TokenSet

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

    private val NAME_TOKENS = TokenSet.create(AsnTypes.UPPER_REFERENCE, AsnTypes.IDENTIFIER)

    /**
     * The name token of [typeAssignment] (its leading `UPPER_REFERENCE`, also if the name is spelled with a lowercase
     * first letter, which the parser accepts and the annotator reports), or `null` if it is missing (incomplete input).
     */
    fun nameElementOf(typeAssignment: PsiElement): PsiElement? =
        typeAssignment.node?.getChildren(NAME_TOKENS)?.firstOrNull()?.psi

    /**
     * The declared name of [typeAssignment], or `null` if it is missing (incomplete input).
     */
    fun nameOf(typeAssignment: PsiElement): String? = nameElementOf(typeAssignment)?.text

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
