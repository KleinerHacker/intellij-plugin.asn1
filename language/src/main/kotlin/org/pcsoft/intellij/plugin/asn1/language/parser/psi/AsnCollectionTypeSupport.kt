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
 * Null-safe PSI queries around `SEQUENCE OF`/`SET OF` types and their values (X.680 clauses 25, 27). The element type
 * is an ordinary `typeNotation`, either directly below the collection's `typeNotation` or inside a `namedType`
 * (`SET OF port INTEGER`). A collection type that is named by a type assignment is followed to the end of its
 * reference chain first ([AsnTypeResolver.effective]); the element type is returned as it is written. Works on incomplete trees: every query answers `null` or an empty list instead of failing
 * when the expected structure is not there.
 */
object AsnCollectionTypeSupport {
    /**
     * The `namedType` of the element of [typeNotation], or `null` if the element has no name or [typeNotation] is no
     * collection.
     */
    fun namedElementOf(typeNotation: PsiElement): PsiElement? =
        AsnTypeResolver.effective(typeNotation).node?.findChildByType(AsnTypes.NAMED_TYPE)?.psi

    /**
     * The `typeNotation` of the elements of [typeNotation], or `null` if [typeNotation] is no collection or its
     * element type is missing.
     */
    fun elementTypeNotationOf(typeNotation: PsiElement): PsiElement? {
        val collection = AsnTypeResolver.effective(typeNotation)
        return (namedElementOf(collection) ?: collection).node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
    }

    /**
     * The collection `typeNotation` that the `valueList` [valueList] is a value of, or `null` if it cannot be
     * determined.
     */
    fun ownerTypeNotationOfValueList(valueList: PsiElement): PsiElement? =
        valueList.parent?.let(AsnComponentTypeSupport::governingTypeNotation)

    /**
     * The `typeNotation` every element of [valueList] has to match, or `null` if it cannot be determined.
     */
    fun elementTypeNotationOfValueList(valueList: PsiElement): PsiElement? =
        ownerTypeNotationOfValueList(valueList)?.let(::elementTypeNotationOf)

    /**
     * The `namedType` of the elements of [valueList], or `null` if they have no name.
     */
    fun namedElementOfValueList(valueList: PsiElement): PsiElement? =
        ownerTypeNotationOfValueList(valueList)?.let(::namedElementOf)

    /**
     * The unnamed values of [valueList], in order; a named element value is a `namedValue` of its own.
     */
    fun valuesOf(valueList: PsiElement): List<PsiElement> =
        valueList.children.filter { it.node?.elementType == AsnTypes.VALUE_NOTATION }
}
