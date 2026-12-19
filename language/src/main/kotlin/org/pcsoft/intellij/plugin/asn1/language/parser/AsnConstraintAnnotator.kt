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
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintEvaluator
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnGovernor
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnPattern
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnPatternTranslator
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueEvaluator
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTimeSettings
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue

/**
 * Checks constraints (X.680 clauses 49 to 53): whether each of them fits its type, whether the values written in it
 * are correct, and whether the values of a constrained type satisfy it. Works on incomplete trees; whatever cannot be
 * determined is not reported.
 */
class AsnConstraintAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        checkApplicable(element, holder)
        when (element.node?.elementType) {
            AsnTypes.VALUE_NOTATION -> checkValue(element, holder)
            AsnTypes.VALUE_RANGE -> checkRange(element, holder)
            AsnTypes.CONTAINED_SUBTYPE -> checkContainedSubtype(element, holder)
            AsnTypes.MULTIPLE_TYPE_CONSTRAINTS -> checkComponentConstraints(element, holder)
            AsnTypes.PATTERN_CONSTRAINT -> checkPattern(element, holder)
            AsnTypes.PROPERTY_SETTINGS -> checkSettings(element, holder)
            AsnTypes.TABLE_CONSTRAINT -> checkTableConstraint(element, holder)
            AsnTypes.AT_COMPONENT_REF -> checkAtComponentRef(element, holder)
        }
        if (element.node?.elementType in KEYWORD_CARRIERS) checkRepeatedKeywords(element, holder)
    }

    /**
     * Reports the leading keywords of a constraint that are written more than once (`SIZE SIZE (1)`), every one
     * behind the first. The grammar accepts them, so the rest of the constraint stays intact.
     */
    private fun checkRepeatedKeywords(element: PsiElement, holder: AnnotationHolder) {
        val seen = HashSet<IElementType>()
        var child = element.node?.firstChildNode
        while (child != null) {
            val key = if (child.elementType in PRESENCE_KEYWORDS) AsnTypes.PRESENT_KEYWORD else child.elementType
            if (child.elementType in REPEATABLE_KEYWORDS && !seen.add(key)) {
                error(holder, child.psi, "annotator.constraint.keyword-repeated", child.text)
            }
            child = child.treeNext
        }
    }

    private fun error(holder: AnnotationHolder, element: PsiElement, key: String, vararg parameters: Any) {
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message(key, *parameters))
            .range(element)
            .create()
    }

    private fun checkApplicable(element: PsiElement, holder: AnnotationHolder) {
        if (AsnConstraintSupport.isApplicable(element)) return
        val kind = AsnConstraintSupport.kindOf(element) ?: return
        if (AsnConstraintSupport.isInAlphabet(element)) {
            error(holder, element, "annotator.constraint.not-in-alphabet", kind.label)
            return
        }
        val type = AsnConstraintSupport.governorOfElement(element)?.builtinType ?: return
        error(holder, element, "annotator.constraint.not-applicable", kind.label, type.phrase)
    }

    private fun checkValue(valueNotation: PsiElement, holder: AnnotationHolder) {
        val governor = AsnConstraintSupport.governorOfValue(valueNotation)
        if (governor != null) {
            checkConstraintValue(valueNotation, governor, holder)
            return
        }
        val typeNotation = AsnComponentTypeSupport.writtenGoverningTypeNotation(valueNotation) ?: return
        checkAssignedValue(valueNotation, AsnConstraintSupport.governorOfType(typeNotation), holder)
    }

    /**
     * Checks a value of a constrained type against every constraint of that type, also the ones of the types it
     * refers to (type assignments).
     */
    private fun checkAssignedValue(valueNotation: PsiElement, governor: AsnGovernor, holder: AnnotationHolder) {
        val constraints = AsnConstraintSupport.constraintsOfGovernor(governor)
        if (constraints.isEmpty()) return
        val value = AsnValueEvaluator.evaluate(valueNotation, governor) ?: return
        val results = constraints.map { it to AsnConstraintEvaluator.evaluate(value, it, governor) }
        val violated = results.firstOrNull { it.second == AsnConstraintResult.VIOLATED }
        if (violated != null) {
            error(holder, valueNotation, "annotator.constraint.violated", violated.first.text)
            return
        }
        val outside = results.firstOrNull { it.second == AsnConstraintResult.OUTSIDE_ROOT } ?: return
        holder.newAnnotation(
            HighlightSeverity.WARNING,
            AsnBundle.message("annotator.constraint.outside-root", outside.first.text),
        ).range(valueNotation).create()
    }

    /**
     * Checks a value written as part of a constraint: its form, that a size is not negative and that it is part of
     * the type as restricted by the constraints applied before. Skipped inside a constraint that does not fit its
     * type, which is reported already.
     */
    private fun checkConstraintValue(valueNotation: PsiElement, governor: AsnGovernor, holder: AnnotationHolder) {
        val inapplicable = generateSequence(valueNotation.parent) { it.parent }
            .takeWhile { it.node?.elementType != AsnTypes.TYPE_NOTATION }
            .any { !AsnConstraintSupport.isApplicable(it) }
        if (inapplicable) return
        val type = governor.builtinType ?: return
        if (AsnValueTypeSupport.isMismatch(type, valueNotation)) {
            error(holder, valueNotation, "annotator.constraint.value.type-mismatch", type.phrase)
            return
        }
        val item = valueNotation.parent ?: return
        val itemType = item.node?.elementType
        if (itemType != AsnTypes.SINGLE_VALUE && itemType != AsnTypes.LOWER_ENDPOINT &&
            itemType != AsnTypes.UPPER_ENDPOINT
        ) {
            return
        }
        if (AsnConstraintSupport.isInAlphabet(item)) return
        val constraint = AsnConstraintSupport.enclosingConstraint(item) ?: return
        val value = AsnValueEvaluator.evaluate(valueNotation, governor) ?: return
        if (constraint.parent?.node?.elementType == AsnTypes.SIZE_CONSTRAINT) {
            if (value is AsnValue.Numeric && value.rank == 0 && value.value.signum() < 0) {
                error(holder, valueNotation, "annotator.constraint.size.negative")
            }
            return
        }
        val typeNotation = constraint.parent?.takeIf { it.node?.elementType == AsnTypes.TYPE_NOTATION } ?: return
        // The constraints in front of this one and the ones of the types the type refers to restrict it as well.
        val restricting = AsnConstraintSupport.constraintsOf(typeNotation).takeWhile { it != constraint } +
            AsnTypeResolver.resolve(typeNotation).chain.drop(1).flatMap(AsnConstraintSupport::constraintsOf)
        val excluded = restricting
            .any { AsnConstraintEvaluator.evaluate(value, it, governor) == AsnConstraintResult.VIOLATED }
        if (excluded) error(holder, valueNotation, "annotator.constraint.value.not-in-parent")
    }

    private fun checkRange(range: PsiElement, holder: AnnotationHolder) {
        if (!AsnConstraintSupport.isApplicable(range)) return
        val governor = AsnConstraintSupport.governorOfElement(range) ?: return
        val bounds = AsnConstraintEvaluator.boundsOf(range, governor) ?: return
        var lower = bounds.lower
        var upper = bounds.upper
        if (AsnConstraintSupport.isInAlphabet(range)) {
            for (bound in listOfNotNull(lower, upper)) {
                if (bound is AsnValue.Text && AsnConstraintEvaluator.codePointOf(bound) == null) {
                    error(holder, range, "annotator.constraint.range.not-a-character")
                    return
                }
            }
            lower = (lower as? AsnValue.Text)?.let(AsnConstraintEvaluator::codePointOf)
            upper = (upper as? AsnValue.Text)?.let(AsnConstraintEvaluator::codePointOf)
        }
        if (lower !is AsnValue.Numeric || upper !is AsnValue.Numeric) return
        val comparison = lower.compareTo(upper)
        if (comparison > 0 || (comparison == 0 && (bounds.lowerOpen || bounds.upperOpen))) {
            error(holder, range, "annotator.constraint.range.empty")
        }
    }

    private fun checkContainedSubtype(containedSubtype: PsiElement, holder: AnnotationHolder) {
        if (!AsnConstraintSupport.isApplicable(containedSubtype)) return
        val parent = AsnConstraintSupport.governorOfElement(containedSubtype)?.builtinType ?: return
        val typeNotation = containedSubtype.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
        val type = AsnConstraintSupport.builtinTypeOf(typeNotation) ?: return
        if (type != parent) {
            error(holder, typeNotation, "annotator.constraint.contained.type-mismatch", parent.phrase)
        }
    }

    /** Checks the names and presence constraints of a `WITH COMPONENTS` list (clause 51.8). */
    private fun checkComponentConstraints(list: PsiElement, holder: AnnotationHolder) {
        val governor = AsnConstraintSupport.governorOfElement(list) ?: return
        val type = governor.builtinType
        if (type != AsnBuiltinType.SEQUENCE && type != AsnBuiltinType.SET && type != AsnBuiltinType.CHOICE) return
        val componentTypeList = AsnConstraintSupport.componentTypeListOf(list) ?: return
        val declared = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
        val seen = mutableSetOf<String>()
        var lastIndex = -1
        var presentCount = 0
        for (namedConstraint in list.children.filter { it.node?.elementType == AsnTypes.NAMED_CONSTRAINT }) {
            val ref = namedConstraint.node?.findChildByType(AsnTypes.CONSTRAINT_COMPONENT_REF)?.psi ?: continue
            val index = declared.indexOfFirst { AsnComponentTypeSupport.nameOf(it) == ref.text }
            if (index < 0) {
                error(holder, ref, "annotator.constraint.component.unknown", ref.text)
                continue
            }
            if (!seen.add(ref.text)) {
                error(holder, ref, "annotator.constraint.component.duplicate")
            } else if (type == AsnBuiltinType.SEQUENCE && index < lastIndex) {
                error(holder, ref, "annotator.constraint.component.order")
            }
            lastIndex = maxOf(lastIndex, index)

            val presence =
                namedConstraint.node?.findChildByType(AsnTypes.PRESENCE_CONSTRAINT)?.psi ?: continue
            val keyword = presence.firstChild?.node?.elementType
            if (type == AsnBuiltinType.CHOICE) {
                if (keyword == AsnTypes.OPTIONAL_KEYWORD) {
                    error(holder, presence, "annotator.constraint.presence.optional-in-choice")
                } else if (keyword == AsnTypes.PRESENT_KEYWORD && ++presentCount > 1) {
                    error(holder, presence, "annotator.constraint.presence.second-present")
                }
            } else if (!AsnConstraintEvaluator.isOptional(declared[index])) {
                error(holder, presence, "annotator.constraint.presence.not-optional")
            }
        }
    }

    private fun stringBehind(element: PsiElement): String? {
        val valueNotation = element.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return null
        if (PsiTreeUtil.hasErrorElements(valueNotation)) return null
        val governor = AsnConstraintSupport.governorOfValue(valueNotation) ?: return null
        return (AsnValueEvaluator.evaluate(valueNotation, governor) as? AsnValue.Text)?.value
    }

    private fun checkPattern(patternConstraint: PsiElement, holder: AnnotationHolder) {
        val pattern = stringBehind(patternConstraint) ?: return
        if (AsnPatternTranslator.translate(pattern) == AsnPattern.Invalid) {
            error(holder, patternConstraint, "annotator.constraint.pattern.invalid")
        }
    }

    private fun checkSettings(propertySettings: PsiElement, holder: AnnotationHolder) {
        val settings = stringBehind(propertySettings) ?: return
        val invalid = AsnTimeSettings.firstInvalidPart(settings) ?: return
        error(holder, propertySettings, "annotator.constraint.settings.invalid", invalid)
    }

    /**
     * Checks a table constraint (X.682 clauses 10 to 12): it restricts an `objectClassFieldType` only, and its
     * object set is one of the class that field's class names.
     */
    private fun checkTableConstraint(tableConstraint: PsiElement, holder: AnnotationHolder) {
        val typeNotation = tableConstraint.parent?.takeIf { it.node?.elementType == AsnTypes.CONSTRAINT }
            ?.parent?.takeIf { it.node?.elementType == AsnTypes.TYPE_NOTATION }
        val fieldType = typeNotation?.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi
        val elementRef = tableConstraint.node?.findChildByType(AsnTypes.OBJECT_SET_ELEMENT_REF)?.psi
        if (fieldType == null) {
            error(holder, tableConstraint, "annotator.constraint.table.not-field-type")
            return
        }
        if (elementRef == null) return
        val target = AsnObjectSetSupport.resolveElement(elementRef)
        if (target == null) {
            holder.newAnnotation(
                HighlightSeverity.ERROR,
                AsnBundle.message("annotator.constraint.table.set-unknown", elementRef.text),
            ).range(elementRef).textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE).create()
            return
        }
        val fieldClass = AsnObjectClassFieldSupport.classOf(fieldType)
        val targetClass = AsnObjectSetSupport.classOfTarget(target)
        if (fieldClass != null && targetClass != null && fieldClass != targetClass) {
            error(holder, elementRef, "annotator.constraint.table.class-mismatch")
        }
    }

    /**
     * Checks the relational ("at") reference of a table constraint: it is written inside a structured type and
     * names one of its components.
     */
    private fun checkAtComponentRef(ref: PsiElement, holder: AnnotationHolder) {
        if (AsnObjectClassFieldSupport.siblingListOf(ref) == null) {
            error(holder, ref, "annotator.constraint.relational.no-structure")
            return
        }
        if (AsnObjectClassFieldSupport.resolveAtComponentRef(ref) == null) {
            holder.newAnnotation(
                HighlightSeverity.ERROR,
                AsnBundle.message("annotator.constraint.relational.unknown", ref.text),
            ).range(ref).textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE).create()
        }
    }

    private companion object {
        /** The elements whose leading keyword may be written more than once. */
        val KEYWORD_CARRIERS = setOf(
            AsnTypes.SIZE_CONSTRAINT, AsnTypes.PERMITTED_ALPHABET, AsnTypes.PATTERN_CONSTRAINT, AsnTypes.PROPERTY_SETTINGS,
            AsnTypes.INNER_TYPE_CONSTRAINTS, AsnTypes.CONTENTS_CONSTRAINT, AsnTypes.CONTAINED_SUBTYPE, AsnTypes.EXCLUSIONS,
            AsnTypes.LOWER_ENDPOINT, AsnTypes.UPPER_ENDPOINT, AsnTypes.PRESENCE_CONSTRAINT,
        )

        /** The keywords of those elements that the grammar accepts more than once. */
        val REPEATABLE_KEYWORDS = setOf(
            AsnTypes.SIZE_KEYWORD, AsnTypes.FROM_KEYWORD, AsnTypes.PATTERN_KEYWORD, AsnTypes.SETTINGS_KEYWORD,
            AsnTypes.WITH_KEYWORD, AsnTypes.COMPONENT_KEYWORD, AsnTypes.COMPONENTS_KEYWORD, AsnTypes.CONTAINING_KEYWORD,
            AsnTypes.INCLUDES_KEYWORD, AsnTypes.EXCEPT_KEYWORD, AsnTypes.MIN_KEYWORD, AsnTypes.MAX_KEYWORD,
            AsnTypes.PRESENT_KEYWORD, AsnTypes.ABSENT_KEYWORD, AsnTypes.OPTIONAL_KEYWORD,
        )

        /** The presence keywords: any two of them in one constraint are a repetition, whichever they are. */
        val PRESENCE_KEYWORDS = setOf(AsnTypes.PRESENT_KEYWORD, AsnTypes.ABSENT_KEYWORD, AsnTypes.OPTIONAL_KEYWORD)
    }
}
