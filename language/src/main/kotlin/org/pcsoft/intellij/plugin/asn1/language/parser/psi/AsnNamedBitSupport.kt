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
 * Null-safe PSI queries around named bits (X.680 clause 22.1/22.4, `BIT STRING { urgent(0), active(1) }`). Works
 * on incomplete trees: every query answers `null` or an empty list instead of failing when the expected structure
 * is not there.
 */
object AsnNamedBitSupport {
    /**
     * The `typeNotation` governing the value that [element] is written in
     * ([AsnComponentTypeSupport.governingTypeNotationOfReference]), or `null` if it cannot be determined.
     */
    fun ownerTypeNotation(element: PsiElement): PsiElement? =
        AsnComponentTypeSupport.governingTypeNotationOfReference(element)

    /**
     * The `namedBitList` of the [ownerTypeNotation] of [element], or `null` if there is no such type or it has no
     * named bit list.
     */
    fun ownerNamedBitList(element: PsiElement): PsiElement? =
        ownerTypeNotation(element)?.node?.findChildByType(AsnTypes.NAMED_BIT_LIST)?.psi

    /**
     * Whether the [ownerTypeNotation] of [element] is written as the builtin type `BIT STRING`, regardless of
     * whether it actually declares a named bit list.
     */
    fun isOwnerBitString(element: PsiElement): Boolean {
        val typeNotation = ownerTypeNotation(element) ?: return false
        return AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) == AsnBuiltinType.BIT_STRING
    }

    /**
     * Every `namedBit` declared directly inside [namedBitList], in order.
     */
    fun namedBitsOf(namedBitList: PsiElement): List<PsiElement> =
        namedBitList.children.filter { it.node?.elementType == AsnTypes.NAMED_BIT }

    /**
     * The declared name of [namedBit] (its leading `IDENTIFIER`), or `null` if it is missing (incomplete input).
     */
    fun nameOf(namedBit: PsiElement): String? =
        namedBit.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * The `namedBit` declared inside [namedBitList] whose name equals [name], or `null` if there is none.
     */
    fun namedBitByName(namedBitList: PsiElement, name: String): PsiElement? =
        namedBitsOf(namedBitList).firstOrNull { nameOf(it) == name }
}
