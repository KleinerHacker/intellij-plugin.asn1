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

import com.intellij.openapi.progress.ProgressManager
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.SATISFIED
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.UNKNOWN
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult.VIOLATED
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue
import java.math.BigDecimal

/**
 * Checks values against constraints. Not decidable, and therefore [AsnConstraintResult.UNKNOWN], are incomplete
 * constraints, time ranges and `SETTINGS`, `CONSTRAINED BY`, `CONTAINING`/`ENCODED BY` and references to user
 * defined types.
 */
object AsnConstraintEvaluator {
    /**
     * Checks [value] against [constraint], a `constraint` or the `sizeConstraint` of a collection, applied to the
     * type described by [governor].
     */
    fun evaluate(value: AsnValue, constraint: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        if (PsiTreeUtil.hasErrorElements(constraint)) return UNKNOWN
        return if (constraint.node?.elementType == AsnTypes.SIZE_CONSTRAINT) {
            size(value, constraint, governor)
        } else {
            constraint(value, constraint, governor, alphabet = false)
        }
    }

    private fun constraint(
        value: AsnValue,
        constraint: PsiElement,
        governor: AsnGovernor,
        alphabet: Boolean,
    ): AsnConstraintResult {
        ProgressManager.checkCanceled()
        val specs = constraint.children.filter { it.node?.elementType == AsnTypes.ELEMENT_SET_SPEC }
        if (specs.isEmpty()) return UNKNOWN
        val result = specs.map { elementSet(value, it, governor, alphabet) }.reduce(AsnConstraintResult::or)
        val extensible = constraint.node?.findChildByType(AsnTypes.ELLIPSIS) != null
        return if (extensible && result == VIOLATED) AsnConstraintResult.OUTSIDE_ROOT else result
    }

    private fun elementSet(
        value: AsnValue,
        spec: PsiElement,
        governor: AsnGovernor,
        alphabet: Boolean,
    ): AsnConstraintResult {
        if (spec.node?.findChildByType(AsnTypes.ALL_KEYWORD) != null) {
            val excluded = spec.node?.findChildByType(AsnTypes.EXCLUSIONS)?.psi ?: return UNKNOWN
            return element(value, excluded.firstChildElement(), governor, alphabet).negate()
        }
        val unions = spec.children.filter { it.node?.elementType == AsnTypes.INTERSECTIONS }.map { intersections ->
            intersections.children.filter { it.node?.elementType == AsnTypes.INTERSECTION_ELEMENTS }
                .map { item ->
                    val result = element(value, item.firstChildElement(), governor, alphabet)
                    val exclusions = item.node?.findChildByType(AsnTypes.EXCLUSIONS)?.psi
                    if (exclusions == null) {
                        result
                    } else {
                        result and element(value, exclusions.firstChildElement(), governor, alphabet).negate()
                    }
                }
                .reduceOrNull(AsnConstraintResult::and) ?: UNKNOWN
        }
        return unions.reduceOrNull(AsnConstraintResult::or) ?: UNKNOWN
    }

    private fun PsiElement.firstChildElement(): PsiElement? = children.firstOrNull()

    private fun element(
        value: AsnValue,
        element: PsiElement?,
        governor: AsnGovernor,
        alphabet: Boolean,
    ): AsnConstraintResult = if (element == null) UNKNOWN else when (element.node?.elementType) {
        AsnTypes.SINGLE_VALUE -> singleValue(value, element, governor, alphabet)
        AsnTypes.VALUE_RANGE -> range(value, element, governor, alphabet)
        AsnTypes.CONTAINED_SUBTYPE -> containedSubtype(value, element, governor)
        AsnTypes.SIZE_CONSTRAINT -> size(value, element, governor)
        AsnTypes.PERMITTED_ALPHABET -> permittedAlphabet(value, element, governor)
        AsnTypes.PATTERN_CONSTRAINT -> pattern(value, element)
        AsnTypes.INNER_TYPE_CONSTRAINTS -> innerType(value, element, governor)
        AsnTypes.PARENTHESIZED_ELEMENTS -> element.node?.findChildByType(AsnTypes.ELEMENT_SET_SPEC)?.psi
            ?.let { elementSet(value, it, governor, alphabet) } ?: UNKNOWN

        else -> UNKNOWN
    }

    private fun singleValue(
        value: AsnValue,
        element: PsiElement,
        governor: AsnGovernor,
        alphabet: Boolean,
    ): AsnConstraintResult {
        val notation = element.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return UNKNOWN
        val expected = AsnValueEvaluator.evaluate(notation, governor) ?: return UNKNOWN
        if (alphabet) {
            // Inside FROM a string stands for the set of its characters.
            if (value !is AsnValue.Text || expected !is AsnValue.Text) return UNKNOWN
            return AsnConstraintResult.of(expected.value.contains(value.value))
        }
        if (value::class != expected::class) return UNKNOWN
        if (value == expected) return SATISFIED
        return if (isComplete(value) && isComplete(expected)) VIOLATED else UNKNOWN
    }

    private fun isComplete(value: AsnValue?): Boolean = when (value) {
        null -> false
        is AsnValue.Record -> value.components.values.all(::isComplete)
        is AsnValue.Items -> value.elements.all(::isComplete)
        is AsnValue.Chosen -> isComplete(value.value)
        else -> true
    }

    private fun range(
        value: AsnValue,
        range: PsiElement,
        governor: AsnGovernor,
        alphabet: Boolean,
    ): AsnConstraintResult {
        val bounds = boundsOf(range, governor) ?: return UNKNOWN
        val number = if (alphabet) {
            (value as? AsnValue.Text)?.let(::codePointOf)
        } else {
            value as? AsnValue.Numeric
        } ?: return UNKNOWN
        fun bound(bound: AsnValue?): AsnValue.Numeric? =
            if (alphabet) (bound as? AsnValue.Text)?.let(::codePointOf) else bound as? AsnValue.Numeric

        val lower = bounds.lower?.let { bound(it) ?: return UNKNOWN }
        val upper = bounds.upper?.let { bound(it) ?: return UNKNOWN }
        val aboveLower = lower == null || if (bounds.lowerOpen) number > lower else number >= lower
        val belowUpper = upper == null || if (bounds.upperOpen) number < upper else number <= upper
        return AsnConstraintResult.of(aboveLower && belowUpper)
    }

    /** The single character of [text] as a number, or `null` if it is not exactly one character. */
    fun codePointOf(text: AsnValue.Text): AsnValue.Numeric? {
        if (text.value.codePointCount(0, text.value.length) != 1) return null
        return AsnValue.Numeric.of(BigDecimal.valueOf(text.value.codePointAt(0).toLong()))
    }

    /**
     * The endpoints of a `valueRange`.
     *
     * @property lower The lower endpoint, `null` for `MIN`.
     * @property upper The upper endpoint, `null` for `MAX`.
     * @property lowerOpen Whether the lower endpoint itself is excluded.
     * @property upperOpen Whether the upper endpoint itself is excluded.
     */
    class Bounds(val lower: AsnValue?, val upper: AsnValue?, val lowerOpen: Boolean, val upperOpen: Boolean)

    /** The endpoints of [range], or `null` if one of them cannot be determined. */
    fun boundsOf(range: PsiElement, governor: AsnGovernor): Bounds? {
        val lowerEndpoint = range.node?.findChildByType(AsnTypes.LOWER_ENDPOINT)?.psi ?: return null
        val upperEndpoint = range.node?.findChildByType(AsnTypes.UPPER_ENDPOINT)?.psi ?: return null
        val lower = lowerEndpoint.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
            ?.let { AsnValueEvaluator.evaluate(it, governor) ?: return null }
        val upper = upperEndpoint.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
            ?.let { AsnValueEvaluator.evaluate(it, governor) ?: return null }
        val operator = range.node.findChildByType(AsnTypes.RANGE) ?: return null
        val open = generateSequence(range.node.firstChildNode) { it.treeNext }
            .filter { it.elementType == AsnTypes.LESS }
            .toList()
        return Bounds(
            lower,
            upper,
            open.any { it.startOffset < operator.startOffset },
            open.any { it.startOffset > operator.startOffset },
        )
    }

    private fun containedSubtype(value: AsnValue, element: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        val typeNotation = element.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return UNKNOWN
        val type = AsnConstraintSupport.builtinTypeOf(typeNotation) ?: return UNKNOWN
        val parent = governor.builtinType ?: return UNKNOWN
        if (type != parent) return UNKNOWN
        val target = AsnConstraintSupport.governorOfType(typeNotation)
        val result = AsnTypeResolver.constraintsAlongChain(typeNotation)
            .map { evaluate(value, it, target) }
            .fold(SATISFIED, AsnConstraintResult::and)
        // Only the extension root of the contained type counts (clause 51.3.2).
        return if (result == AsnConstraintResult.OUTSIDE_ROOT) VIOLATED else result
    }

    /** The size of [value] in the unit of [type] (clause 51.5.4), or `null` if it has no determinable size. */
    private fun sizeOf(value: AsnValue, type: AsnBuiltinType?): Int? = when (value) {
        is AsnValue.Text -> value.value.codePointCount(0, value.value.length)
        is AsnValue.Items -> value.elements.size
        is AsnValue.Bits -> when (type) {
            AsnBuiltinType.BIT_STRING -> value.digits.length
            AsnBuiltinType.OCTET_STRING -> (value.digits.length + 7) / 8
            else -> null
        }

        else -> null
    }

    private fun size(value: AsnValue, element: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        val constraint = element.node?.findChildByType(AsnTypes.CONSTRAINT)?.psi ?: return UNKNOWN
        val size = sizeOf(value, governor.builtinType) ?: return UNKNOWN
        return constraint(
            AsnValue.Numeric.of(BigDecimal.valueOf(size.toLong())),
            constraint,
            AsnGovernor(AsnBuiltinType.INTEGER, null),
            alphabet = false,
        )
    }

    private fun permittedAlphabet(value: AsnValue, element: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        val constraint = element.node?.findChildByType(AsnTypes.CONSTRAINT)?.psi ?: return UNKNOWN
        val text = value as? AsnValue.Text ?: return UNKNOWN
        return text.value.codePoints().toArray().distinct()
            .map { constraint(AsnValue.Text(String(Character.toChars(it))), constraint, governor, alphabet = true) }
            .fold(SATISFIED, AsnConstraintResult::and)
    }

    private fun pattern(value: AsnValue, element: PsiElement): AsnConstraintResult {
        val notation = element.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return UNKNOWN
        val governor = AsnGovernor(AsnBuiltinType.UTF8_STRING, null)
        val pattern = AsnValueEvaluator.evaluate(notation, governor) as? AsnValue.Text ?: return UNKNOWN
        val translated = AsnPatternTranslator.translate(pattern.value) as? AsnPattern.Valid ?: return UNKNOWN
        val text = value as? AsnValue.Text ?: return UNKNOWN
        return AsnConstraintResult.of(translated.regex.matches(text.value))
    }

    private fun innerType(value: AsnValue, element: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        val list = element.node?.findChildByType(AsnTypes.MULTIPLE_TYPE_CONSTRAINTS)?.psi
        if (list == null) {
            val constraint = element.node?.findChildByType(AsnTypes.CONSTRAINT)?.psi ?: return UNKNOWN
            val items = value as? AsnValue.Items ?: return UNKNOWN
            val elementType =
                governor.typeNotation?.let(AsnCollectionTypeSupport::elementTypeNotationOf) ?: return UNKNOWN
            val elementGovernor = AsnConstraintSupport.governorOfType(elementType)
            return items.elements
                .map { item -> item?.let { constraint(it, constraint, elementGovernor, alphabet = false) } ?: UNKNOWN }
                .fold(SATISFIED, AsnConstraintResult::and)
        }
        return components(value, list, governor)
    }

    private fun components(value: AsnValue, list: PsiElement, governor: AsnGovernor): AsnConstraintResult {
        val present: Map<String, AsnValue?> = when (value) {
            is AsnValue.Record -> value.components
            is AsnValue.Chosen -> mapOf(value.name to value.value)
            else -> return UNKNOWN
        }
        val componentTypeList =
            governor.typeNotation?.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return UNKNOWN
        val choice = governor.builtinType == AsnBuiltinType.CHOICE
        val partial = list.node?.findChildByType(AsnTypes.ELLIPSIS) != null
        var result = SATISFIED
        val listed = mutableSetOf<String>()
        for (namedConstraint in list.children.filter { it.node?.elementType == AsnTypes.NAMED_CONSTRAINT }) {
            val name = namedConstraint.node?.findChildByType(AsnTypes.CONSTRAINT_COMPONENT_REF)?.text ?: continue
            val component = AsnComponentTypeSupport.componentTypeByName(componentTypeList, name) ?: return UNKNOWN
            listed.add(name)
            val presence = namedConstraint.node?.findChildByType(AsnTypes.PRESENCE_CONSTRAINT)?.psi
                ?.firstChild?.node?.elementType
                // Without "..." a listed OPTIONAL component has to be present (clause 51.8.10.3).
                ?: AsnTypes.PRESENT_KEYWORD.takeIf { !partial && !choice && isOptional(component) }
            val isPresent = name in present
            if (presence == AsnTypes.PRESENT_KEYWORD && !isPresent) result = result and VIOLATED
            if (presence == AsnTypes.ABSENT_KEYWORD && isPresent) result = result and VIOLATED
            val constraint = namedConstraint.node?.findChildByType(AsnTypes.CONSTRAINT)?.psi
            if (isPresent && constraint != null) {
                val type = component.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return UNKNOWN
                val inner = present[name]
                result = result and if (inner == null) {
                    UNKNOWN
                } else {
                    constraint(inner, constraint, AsnConstraintSupport.governorOfType(type), alphabet = false)
                }
            }
        }
        if (!partial) {
            // Without "..." every component that may be absent and is not listed has to be absent (clause 51.8.7).
            val forbidden = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
                .filter { choice || isOptional(it) }
                .mapNotNull(AsnComponentTypeSupport::nameOf)
                .filterNot { it in listed }
            if (forbidden.any { it in present }) result = result and VIOLATED
        }
        return result
    }

    /** Whether [componentType] is marked `OPTIONAL`. */
    fun isOptional(componentType: PsiElement): Boolean =
        componentType.node?.findChildByType(AsnTypes.COMPONENT_OPTIONALITY)
            ?.findChildByType(AsnTypes.OPTIONAL_KEYWORD) != null
}
