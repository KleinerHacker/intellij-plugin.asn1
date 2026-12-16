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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintKind

/**
 * The type the values of a constraint belong to.
 *
 * @property builtinType The builtin type, or `null` for a type that is no builtin type or cannot be resolved. A type
 * assigned by a type reference is the builtin type at the end of the reference chain ([AsnTypeResolver]).
 * @property typeNotation The type notation that carries the structure of the type (its lists, its builtin type
 * phrase): at the end of the reference chain. `null` for an implied type such as the `INTEGER` of a `SIZE`
 * constraint.
 * @property declaredTypeNotation The type notation as it is written where the type is used, whose constraints and
 * those of its reference chain restrict the values; the same as [typeNotation] unless it is a type reference.
 */
class AsnGovernor(
    val builtinType: AsnBuiltinType?,
    val typeNotation: PsiElement?,
    val declaredTypeNotation: PsiElement? = typeNotation,
)

/**
 * Null-safe PSI queries around constraints (X.680 clauses 49 to 53). Works on incomplete trees: every query answers
 * `null` or an empty list instead of failing when the expected structure is not there.
 */
object AsnConstraintSupport {
    /**
     * The builtin type [typeNotation] is written as, or the one at the end of its reference chain if it names a type
     * assignment; `null` if it is no builtin type or the chain cannot be resolved.
     */
    fun builtinTypeOf(typeNotation: PsiElement): AsnBuiltinType? = AsnTypeResolver.builtinTypeOf(typeNotation)

    /** The governor for a constraint applied to [typeNotation]. */
    fun governorOfType(typeNotation: PsiElement): AsnGovernor =
        AsnGovernor(builtinTypeOf(typeNotation), AsnTypeResolver.effective(typeNotation), typeNotation)

    /**
     * Every constraint a value of [governor]'s type has to satisfy: the ones written at the type and the ones of every
     * type it refers to. Empty for an implied type.
     */
    fun constraintsOfGovernor(governor: AsnGovernor): List<PsiElement> =
        governor.declaredTypeNotation?.let(AsnTypeResolver::constraintsAlongChain).orEmpty()

    /**
     * The constraints applied to [typeNotation], in order: every `constraint` and the `sizeConstraint` of a
     * `SEQUENCE SIZE (...) OF`.
     */
    fun constraintsOf(typeNotation: PsiElement): List<PsiElement> =
        typeNotation.children.filter {
            it.node?.elementType == AsnTypes.CONSTRAINT || it.node?.elementType == AsnTypes.SIZE_CONSTRAINT
        }

    /** The innermost `constraint` around [element], or `null`. */
    fun enclosingConstraint(element: PsiElement): PsiElement? =
        generateSequence(element.parent) { it.parent }
            .takeWhile { it.node?.elementType != AsnTypes.VALUE_ASSIGNMENT && it.node?.elementType != AsnTypes.TYPE_ASSIGNMENT }
            .firstOrNull { it.node?.elementType == AsnTypes.CONSTRAINT }

    /** The governor of the values written directly in [constraint], or `null` if it cannot be determined. */
    fun governorOfConstraint(constraint: PsiElement): AsnGovernor? {
        val parent = constraint.parent ?: return null
        return when (parent.node?.elementType) {
            AsnTypes.TYPE_NOTATION -> governorOfType(parent)
            AsnTypes.SIZE_CONSTRAINT -> AsnGovernor(AsnBuiltinType.INTEGER, null)
            AsnTypes.PERMITTED_ALPHABET -> governorOfElement(parent)
            AsnTypes.INNER_TYPE_CONSTRAINTS -> governorOfElement(parent)?.typeNotation
                ?.let(AsnCollectionTypeSupport::elementTypeNotationOf)
                ?.let(::governorOfType)

            AsnTypes.NAMED_CONSTRAINT -> {
                val ref = parent.node?.findChildByType(AsnTypes.CONSTRAINT_COMPONENT_REF)?.psi ?: return null
                componentOf(ref)?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi?.let(::governorOfType)
            }

            else -> null
        }
    }

    /**
     * The governor of the element set item [element] (e.g. a `sizeConstraint` or a `valueRange`): that of the
     * innermost constraint around it, or, for the `SIZE` of a collection, the collection itself.
     */
    fun governorOfElement(element: PsiElement): AsnGovernor? {
        var current = element.parent
        while (current != null) {
            when (current.node?.elementType) {
                AsnTypes.CONSTRAINT -> return governorOfConstraint(current)
                AsnTypes.TYPE_NOTATION -> return governorOfType(current)
            }
            current = current.parent
        }
        return null
    }

    /** The component of the constrained type that the `constraintComponentRef` [ref] names, or `null`. */
    fun componentOf(ref: PsiElement): PsiElement? {
        val componentTypeList = componentTypeListOf(ref) ?: return null
        return AsnComponentTypeSupport.componentTypeByName(componentTypeList, ref.text)
    }

    /** The component list of the type constrained by the `WITH COMPONENTS` around [element], or `null`. */
    fun componentTypeListOf(element: PsiElement): PsiElement? =
        governorOfElement(element)?.typeNotation?.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi

    /**
     * The governor of [valueNotation] if it is a value written as part of a constraint, otherwise `null`. A value
     * nested inside such a value is not covered, its type follows from the surrounding value.
     */
    fun governorOfValue(valueNotation: PsiElement): AsnGovernor? {
        val parent = valueNotation.parent ?: return null
        return when (parent.node?.elementType) {
            AsnTypes.SINGLE_VALUE, AsnTypes.LOWER_ENDPOINT, AsnTypes.UPPER_ENDPOINT -> governorOfElement(parent)
            AsnTypes.PATTERN_CONSTRAINT -> AsnGovernor(AsnBuiltinType.UTF8_STRING, null)
            AsnTypes.PROPERTY_SETTINGS -> AsnGovernor(AsnBuiltinType.VISIBLE_STRING, null)
            AsnTypes.ENCODED_BY_CLAUSE -> AsnGovernor(AsnBuiltinType.OBJECT_IDENTIFIER, null)
            AsnTypes.EXCEPTION_SPEC -> parent.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
                ?.let(::governorOfType)
                ?: AsnGovernor(AsnBuiltinType.INTEGER, null)

            else -> null
        }
    }

    /**
     * The builtin type a reference written somewhere inside a value has to fit: that of the innermost value around
     * it, also if that type is only implied by a constraint.
     */
    fun builtinTypeOfReference(reference: PsiElement): AsnBuiltinType? {
        val valueNotation = generateSequence(reference.parent) { it.parent }
            .firstOrNull { it.node?.elementType == AsnTypes.VALUE_NOTATION } ?: return null
        governorOfValue(valueNotation)?.let { return it.builtinType }
        return AsnComponentTypeSupport.governingTypeNotation(valueNotation)?.let(::builtinTypeOf)
    }

    /** The kind of the element set item or general constraint [element], or `null` if it is neither. */
    fun kindOf(element: PsiElement): AsnConstraintKind? = when (element.node?.elementType) {
        AsnTypes.SINGLE_VALUE -> AsnConstraintKind.SINGLE_VALUE
        AsnTypes.CONTAINED_SUBTYPE -> AsnConstraintKind.CONTAINED_SUBTYPE
        AsnTypes.VALUE_RANGE -> AsnConstraintKind.VALUE_RANGE
        AsnTypes.SIZE_CONSTRAINT -> AsnConstraintKind.SIZE
        AsnTypes.PERMITTED_ALPHABET -> AsnConstraintKind.PERMITTED_ALPHABET
        AsnTypes.PATTERN_CONSTRAINT -> AsnConstraintKind.PATTERN
        AsnTypes.PROPERTY_SETTINGS -> AsnConstraintKind.SETTINGS
        AsnTypes.INNER_TYPE_CONSTRAINTS ->
            if (element.node?.findChildByType(AsnTypes.COMPONENTS_KEYWORD) != null) {
                AsnConstraintKind.MULTIPLE_INNER
            } else {
                AsnConstraintKind.SINGLE_INNER
            }

        AsnTypes.CONTENTS_CONSTRAINT -> AsnConstraintKind.CONTENTS
        AsnTypes.USER_DEFINED_CONSTRAINT -> AsnConstraintKind.USER_DEFINED
        else -> null
    }

    /** Whether [element] lies inside a permitted alphabet, without a `SIZE` in between. */
    fun isInAlphabet(element: PsiElement): Boolean {
        var current = element.parent
        while (current != null) {
            when (current.node?.elementType) {
                AsnTypes.PERMITTED_ALPHABET -> return true
                AsnTypes.SIZE_CONSTRAINT, AsnTypes.TYPE_NOTATION -> return false
            }
            current = current.parent
        }
        return false
    }

    /** Whether [element] is the item of an applicable kind, or one whose type is unknown. */
    fun isApplicable(element: PsiElement): Boolean {
        val kind = kindOf(element) ?: return true
        val type = governorOfElement(element)?.builtinType ?: return true
        val inAlphabet = isInAlphabet(element)
        // A range of characters is only allowed inside a permitted alphabet.
        if (inAlphabet && kind == AsnConstraintKind.VALUE_RANGE) return true
        return kind.appliesTo(type, inAlphabet)
    }
}
