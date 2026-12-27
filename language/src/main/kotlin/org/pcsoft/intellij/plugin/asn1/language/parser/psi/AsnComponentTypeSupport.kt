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
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnChoiceValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Null-safe PSI queries around structured type components (X.680 clauses 25, 26, 29, e.g.
 * `SEQUENCE { name UTF8String, age INTEGER OPTIONAL }`). Works on incomplete trees: every query answers `null` or
 * an empty list instead of failing when the expected structure is not there.
 */
object AsnComponentTypeSupport {
    /**
     * Whether the `typeNotation` that owns [componentTypeList] is written as the builtin type `CHOICE`.
     */
    fun isOwnerChoice(componentTypeList: PsiElement): Boolean =
        AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(componentTypeList.parent ?: return false)) == AsnBuiltinType.CHOICE

    /**
     * Whether the `typeNotation` that owns [componentTypeList] is written as the builtin type `SEQUENCE` or `SET`
     * (X.680 clauses 25.8/26.6 give both the same named value list syntax).
     */
    fun isOwnerSequenceOrSet(componentTypeList: PsiElement): Boolean {
        val type = AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(componentTypeList.parent ?: return false))
        return type == AsnBuiltinType.SEQUENCE || type == AsnBuiltinType.SET
    }

    /**
     * Every `componentType` declared directly inside [componentTypeList], in order.
     */
    fun componentTypesOf(componentTypeList: PsiElement): List<PsiElement> =
        componentTypeList.children.filter { it.node?.elementType == AsnTypes.COMPONENT_TYPE }

    /**
     * The declared name of [componentType] (its leading `IDENTIFIER`), or `null` if it is missing (incomplete
     * input).
     */
    fun nameOf(componentType: PsiElement): String? =
        componentType.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * The `componentType` declared inside [componentTypeList] whose name equals [name], or `null` if there is
     * none.
     */
    fun componentTypeByName(componentTypeList: PsiElement, name: String): PsiElement? =
        componentTypesOf(componentTypeList).firstOrNull { nameOf(it) == name }

    /**
     * Whether [componentType] is mandatory, i.e. carries neither `OPTIONAL` nor a `DEFAULT` value (X.680 clauses
     * 25.1/26.1: only a `componentType` without a `componentOptionality` must be present in every value).
     */
    fun isMandatory(componentType: PsiElement): Boolean =
        componentType.node?.findChildByType(AsnTypes.COMPONENT_OPTIONALITY) == null

    /**
     * Every `namedValue` declared directly inside [namedValueList], in order.
     */
    fun namedValuesOf(namedValueList: PsiElement): List<PsiElement> =
        namedValueList.children.filter { it.node?.elementType == AsnTypes.NAMED_VALUE }

    /**
     * The `typeNotation` that a `valueNotation` [valueNotation] is itself a value of, found by its exact
     * grammatical position rather than a search for the nearest enclosing `valueAssignment`, since a
     * `namedValue`/`choiceValue` may recurse arbitrarily deep into a nested `namedValueList`/`choiceValue` of its
     * own: a top level value's type sits right next to it in its `valueAssignment`, a `DEFAULT` value's type is
     * its own `componentType`'s type, a `namedValue`/`choiceValue`'s own value is typed by whichever
     * `componentType` its `namedValueRef`/`choiceValueRef` resolves to - so resolving that reference is itself
     * part of finding the answer - and an element of a `valueList`, named or not, has the element type of the
     * list's `SEQUENCE OF`/`SET OF` type. A value written in a constraint belongs to the constrained type
     * ([AsnConstraintSupport.governorOfValue]). Returns `null` if [valueNotation] is not in one of these positions,
     * the reference it would need to resolve does not resolve, or the type is only implied.
     *
     * A type that names a type assignment (X.680 clause 16.1) is followed to the end of its reference chain
     * ([AsnTypeResolver.effective]), so the result carries the lists and the builtin type phrase of the type. Use
     * [writtenGoverningTypeNotation] for the type as it is written, e.g. for its constraints.
     */
    fun governingTypeNotation(valueNotation: PsiElement): PsiElement? =
        writtenGoverningTypeNotation(valueNotation)?.let(AsnTypeResolver::effective)

    /**
     * The `typeNotation` of [governingTypeNotation] exactly as it is written, without following its references.
     */
    fun writtenGoverningTypeNotation(valueNotation: PsiElement): PsiElement? {
        val parent = valueNotation.parent ?: return null
        return when (parent.node?.elementType) {
            AsnTypes.VALUE_ASSIGNMENT -> parent.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
            // The type of a component or, for a class field (X.681 clause 9.4), of the field the DEFAULT belongs to.
            AsnTypes.COMPONENT_OPTIONALITY, AsnTypes.CLASS_FIELD_OPTIONALITY ->
                parent.parent?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi

            AsnTypes.VALUE_LIST -> AsnCollectionTypeSupport.elementTypeNotationOfValueList(parent)

            // The type written in front of the value of an open type (X.681 clause 14.6).
            AsnTypes.OPEN_TYPE_VALUE -> parent.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi

            AsnTypes.NAMED_VALUE -> {
                val list = parent.parent
                if (list?.node?.elementType == AsnTypes.VALUE_LIST) {
                    return AsnCollectionTypeSupport.elementTypeNotationOfValueList(list)
                }
                val ref = parent.node?.findChildByType(AsnTypes.NAMED_VALUE_REF)?.psi ?: return null
                AsnNamedValueReference(ref).resolve()?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
            }

            AsnTypes.CHOICE_VALUE -> {
                val ref = parent.node?.findChildByType(AsnTypes.CHOICE_VALUE_REF)?.psi ?: return null
                AsnChoiceValueReference(ref).resolve()?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
            }

            else -> AsnConstraintSupport.governorOfValue(valueNotation)?.declaredTypeNotation
        }
    }

    /**
     * The `typeNotation` governing a reference [reference] written somewhere inside a value (an enumeration item, a
     * named bit or a value reference): the [governingTypeNotation] of the innermost `valueNotation` around it, so a
     * reference in a `DEFAULT` or in a nested value is typed by its component, not by the value assignment. `null`
     * if there is no such `valueNotation` or its type cannot be determined.
     */
    fun governingTypeNotationOfReference(reference: PsiElement): PsiElement? {
        val valueNotation = generateSequence(reference.parent) { it.parent }
            .firstOrNull { it.node?.elementType == AsnTypes.VALUE_NOTATION } ?: return null
        return governingTypeNotation(valueNotation)
    }

    /**
     * The `componentTypeList` that a `namedValueList` [namedValueList] (`{ name "Max", age 42 }`) must resolve
     * its names against: the one belonging to the governing type notation of the `valueNotation` it is written
     * in, found via [governingTypeNotation].
     */
    fun ownerComponentTypeListOfNamedValueList(namedValueList: PsiElement): PsiElement? {
        val valueNotation = namedValueList.parent ?: return null
        val typeNotation = governingTypeNotation(valueNotation) ?: return null
        return typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi
    }

    /**
     * The `componentTypeList` that a `namedValueRef` [namedValueRef] (`{ name "Max", age 42 }`'s "name"/"age")
     * must resolve its name against, found via [ownerComponentTypeListOfNamedValueList].
     */
    fun ownerComponentTypeListOfNamedValueRef(namedValueRef: PsiElement): PsiElement? {
        val namedValueList = namedValueRef.parent?.parent ?: return null
        return ownerComponentTypeListOfNamedValueList(namedValueList)
    }

    /**
     * The `componentTypeList` that a `choiceValueRef` [choiceValueRef] (`telephone: "..."`'s "telephone") must
     * resolve its name against: the one belonging to the governing type notation of the `choiceValue` it is
     * declared in, found via [governingTypeNotation].
     */
    fun ownerComponentTypeListOfChoiceValueRef(choiceValueRef: PsiElement): PsiElement? {
        val choiceValue = choiceValueRef.parent ?: return null
        val valueNotation = choiceValue.parent ?: return null
        val typeNotation = governingTypeNotation(valueNotation) ?: return null
        return typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi
    }
}
