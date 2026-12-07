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
 * Null-safe PSI queries around enumeration items (X.680 clause 20, `ENUMERATED { yes, no }`). Works on incomplete
 * trees: every query answers `null` or an empty list instead of failing when the expected structure is not there.
 */
object AsnEnumerationSupport {
    /**
     * The `typeNotation` governing the value that [element] is written in
     * ([AsnComponentTypeSupport.governingTypeNotationOfReference]), or `null` if it cannot be determined.
     */
    fun ownerTypeNotation(element: PsiElement): PsiElement? =
        AsnComponentTypeSupport.governingTypeNotationOfReference(element)

    /**
     * The `enumerationItemList` of the [ownerTypeNotation] of [element], or `null` if there is no such type or it
     * has no enumeration item list.
     */
    fun ownerEnumerationItemList(element: PsiElement): PsiElement? =
        ownerTypeNotation(element)?.node?.findChildByType(AsnTypes.ENUMERATION_ITEM_LIST)?.psi

    /**
     * Whether the [ownerTypeNotation] of [element] is written as the builtin type `ENUMERATED`, regardless of
     * whether it actually declares an enumeration item list.
     */
    fun isOwnerEnumerated(element: PsiElement): Boolean {
        val typeNotation = ownerTypeNotation(element) ?: return false
        return AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) == AsnBuiltinType.ENUMERATED
    }

    /**
     * Every `enumerationItem` declared directly inside [enumerationItemList], in order.
     */
    fun enumerationItemsOf(enumerationItemList: PsiElement): List<PsiElement> =
        enumerationItemList.children.filter { it.node?.elementType == AsnTypes.ENUMERATION_ITEM }

    /**
     * The declared name of [enumerationItem] (its leading `IDENTIFIER`), or `null` if it is missing (incomplete
     * input).
     */
    fun nameOf(enumerationItem: PsiElement): String? =
        enumerationItem.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * The `enumerationItem` declared inside [enumerationItemList] whose name equals [name], or `null` if there is
     * none.
     */
    fun enumerationItemByName(enumerationItemList: PsiElement, name: String): PsiElement? =
        enumerationItemsOf(enumerationItemList).firstOrNull { nameOf(it) == name }
}
