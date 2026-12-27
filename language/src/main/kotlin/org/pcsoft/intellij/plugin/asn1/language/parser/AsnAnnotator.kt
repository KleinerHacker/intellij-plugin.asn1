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
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnAddMissingMandatoryComponentsFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnCapitalizeTypeNameFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnExtractTypeFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnExtractTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnLowercaseNameFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveMinusFix
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveUnusedDeclarationFix
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnChoiceValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnConstraintComponentReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedTypeReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnEnumeratedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedBitValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnCollectionTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumerationSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnFiniteValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjIdSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeStatus
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * PSI based highlighting and checks: module name and object identifier arcs get their color, numbers, stray
 * tokens and the defaults of a module header are checked. Works on incomplete trees; elements that are missing or
 * broken are simply skipped.
 */
class AsnAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (isStrayToken(element)) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.unexpected-token"))
                .range(element)
                .create()
            return
        }
        checkNameSpelling(element, holder)
        checkNegativeZeros(element, holder)

        when (element.node?.elementType) {
            AsnTypes.UPPER_REFERENCE -> when (element.parent?.node?.elementType) {
                AsnTypes.MODULE_IDENTIFIER -> color(element, holder, AsnSyntaxHighlighter.MODULE_NAME)
                AsnTypes.TYPE_ASSIGNMENT -> color(element, holder, AsnSyntaxHighlighter.TYPE_NAME)
                AsnTypes.CLASS_ASSIGNMENT -> color(element, holder, AsnSyntaxHighlighter.CLASS_NAME)
                AsnTypes.OBJECT_SET_ASSIGNMENT -> color(element, holder, AsnSyntaxHighlighter.OBJECT_SET_NAME)
            }

            AsnTypes.IDENTIFIER ->
                if (AsnObjIdSupport.isArcName(element)) {
                    color(element, holder, AsnSyntaxHighlighter.OID_ARC_NAME)
                } else if (element.parent?.node?.elementType == AsnTypes.VALUE_ASSIGNMENT) {
                    color(element, holder, AsnSyntaxHighlighter.VALUE_NAME)
                } else if (element.parent?.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT) {
                    color(element, holder, AsnSyntaxHighlighter.OBJECT_NAME)
                } else if (element.parent?.node?.elementType == AsnTypes.MODULE_IDENTIFIER) {
                    color(element, holder, AsnSyntaxHighlighter.MODULE_NAME)
                    holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.module.name.lowercase"))
                        .range(element)
                        .create()
                }

            AsnTypes.NUMBER -> checkNumber(element, holder)
            AsnTypes.BIT_NUMBER, AsnTypes.ENUMERATION_VALUE -> checkWholeNumber(element, holder)
            AsnTypes.NUMBER_FORM, AsnTypes.DEFINITIVE_NUMBER_FORM -> {
                checkWholeNumber(element, holder)
                checkArcNumber(element, holder)
            }
            AsnTypes.MODULE_DEFINITION -> checkHeaderDefaults(element, holder)
            AsnTypes.MODULE_BODY -> {
                checkModuleBodyDuplicates(element, holder)
                checkUnusedValueAssignments(element, holder)
                checkUnusedTypeAssignments(element, holder)
            }
            AsnTypes.TYPE_NOTATION -> {
                checkBuiltinType(element, holder)
                checkEnumeratedHasItemList(element, holder)
                checkChoiceHasComponents(element, holder)
            }
            AsnTypes.VALUE_ASSIGNMENT -> {
                checkValueAssignmentType(element, holder)
                checkInlineStructure(element, holder)
            }
            AsnTypes.TYPE_ASSIGNMENT -> {
                checkTypeAssignmentName(element, holder)
                checkFiniteValue(element, holder)
            }
            AsnTypes.CLASS_ASSIGNMENT, AsnTypes.OBJECT_SET_ASSIGNMENT -> checkTypeAssignmentName(element, holder)
            AsnTypes.DEFINED_TYPE -> checkDefinedType(element, holder)
            AsnTypes.NAMED_BIT_LIST -> {
                checkNamedBitList(element, holder)
                checkUnusedNamedBits(element, holder)
            }
            AsnTypes.NAMED_BIT_VALUE_REF -> checkNamedBitValueRef(element, holder)
            AsnTypes.ENUMERATION_ITEM_LIST -> {
                checkEnumerationItemList(element, holder)
                checkUnusedEnumerationItems(element, holder)
            }
            AsnTypes.ENUMERATED_VALUE_REF -> checkEnumeratedValueRef(element, holder)
            AsnTypes.DEFINED_VALUE -> checkDefinedValue(element, holder)
            AsnTypes.COMPONENT_TYPE_LIST -> {
                checkComponentTypeListDuplicates(element, holder)
                checkUnusedComponentTypes(element, holder)
            }
            AsnTypes.COMPONENT_OPTIONALITY -> {
                checkOptionalityRepeated(element, holder)
                checkOptionalityNotAllowedInChoice(element, holder)
                checkComponentDefaultValueType(element, holder)
            }
            AsnTypes.CLASS_FIELD_OPTIONALITY -> checkComponentDefaultValueType(element, holder)
            AsnTypes.NAMED_VALUE_LIST -> {
                checkNamedValueListDuplicates(element, holder)
                checkMissingMandatoryComponents(element, holder)
            }
            AsnTypes.NAMED_VALUE -> checkNamedValue(element, holder)
            AsnTypes.VALUE_LIST -> checkValueList(element, holder)
            AsnTypes.OPEN_TYPE_VALUE -> checkOpenTypeValue(element, holder)
            AsnTypes.NAMED_VALUE_REF -> checkNamedValueRef(element, holder)
            AsnTypes.CHOICE_VALUE -> checkChoiceValue(element, holder)
            AsnTypes.CHOICE_VALUE_REF -> checkChoiceValueRef(element, holder)
        }
    }

    /**
     * Colors every token of [typeNotation] as a keyword if its whole text is a known builtin type
     * ([AsnBuiltinType]). A type that is not a builtin type (a user defined type or class reference) stays
     * unhighlighted.
     */
    private fun checkBuiltinType(typeNotation: PsiElement, holder: AnnotationHolder) {
        if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) == null) return
        for (token in AsnBuiltinType.typeTokensOf(typeNotation)) {
            color(token, holder, AsnSyntaxHighlighter.KEYWORD)
        }
    }

    /**
     * Checks that an `ENUMERATED` type notation declares its enumeration item list. X.680 clause 20.1 requires
     * the braced `Enumerations` unconditionally (`EnumeratedType ::= ENUMERATED "{" Enumerations "}"`), unlike
     * e.g. `BIT STRING`'s `NamedBitList`, which is genuinely optional.
     */
    private fun checkEnumeratedHasItemList(typeNotation: PsiElement, holder: AnnotationHolder) {
        if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) != AsnBuiltinType.ENUMERATED) return
        if (typeNotation.node?.findChildByType(AsnTypes.ENUMERATION_ITEM_LIST) != null) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.enumeration-item.list-missing"))
            .range(typeNotation)
            .create()
    }

    /**
     * Checks that a `CHOICE` type notation declares at least one component. X.680 clause 29.1 defines
     * `AlternativeTypeLists` as at least one `NamedType`, the same unconditional requirement as `ENUMERATED`'s
     * enumeration item list ([checkEnumeratedHasItemList]); unlike `SEQUENCE`/`SET`, whose component list may be
     * absent or empty.
     */
    private fun checkChoiceHasComponents(typeNotation: PsiElement, holder: AnnotationHolder) {
        if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) != AsnBuiltinType.CHOICE) return
        val componentTypeList = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi
        if (componentTypeList != null && AsnComponentTypeSupport.componentTypesOf(componentTypeList).isNotEmpty()) {
            return
        }
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.component-type.choice-empty"))
            .range(typeNotation)
            .create()
    }

    /**
     * Checks that every top-level `valueAssignment` and every top-level `typeAssignment` of [moduleBody] has a unique
     * name (X.680 clause 16.2 defines a `ValueAssignment` as `identifier Type "::=" Value`, clause 16.1 a
     * `TypeAssignment` as `typereference "::=" Type`; reusing the same name for two assignments of one kind in one
     * module makes every reference to that name ambiguous). The two kinds cannot clash, a value name starts with a
     * lower case and a type name with an upper case letter (a wrong start is reported on its own). The parser accepts any number of assignments with any
     * name, a duplicate is a semantic error checked here, the same pattern as
     * [checkComponentTypeListDuplicates]/[checkNamedValueListDuplicates]/[checkNamedBitList].
     */
    private fun checkModuleBodyDuplicates(moduleBody: PsiElement, holder: AnnotationHolder) {
        val seenNames = mutableSetOf<String>()
        for (valueAssignment in AsnDefinedValueSupport.valueAssignmentsOf(moduleBody)) {
            val nameElement = valueAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi
            if (nameElement != null && !seenNames.add(nameElement.text)) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message("annotator.value-assignment.name.duplicate"),
                ).range(nameElement).create()
            }
        }
        val seenTypeNames = mutableSetOf<String>()
        // A class assignment (X.681 clause 9) and an object set assignment (clause 12) share the name space of the type
        // assignments.
        val namedTypes = moduleBody.children.filter {
            it.node?.elementType.let { type ->
                type == AsnTypes.TYPE_ASSIGNMENT || type == AsnTypes.CLASS_ASSIGNMENT || type == AsnTypes.OBJECT_SET_ASSIGNMENT
            }
        }
        for (typeAssignment in namedTypes) {
            val nameElement = AsnTypeAssignmentSupport.nameElementOf(typeAssignment)
            if (nameElement != null && !seenTypeNames.add(nameElement.text)) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message("annotator.type-assignment.name.duplicate"),
                ).range(nameElement).create()
            }
        }
    }

    /**
     * Checks that every `typeAssignment` of [moduleBody] is referenced by at least one `definedType` somewhere in
     * the same module. A module has no exports (yet), so an assignment that is not referenced inside of it is unused;
     * it is reported with a quickfix that removes it ([AsnRemoveUnusedDeclarationFix]).
     */
    private fun checkUnusedTypeAssignments(moduleBody: PsiElement, holder: AnnotationHolder) {
        val typeAssignments = AsnTypeAssignmentSupport.typeAssignmentsOf(moduleBody)
        if (typeAssignments.isEmpty()) return
        val used = elementsOfType(moduleBody, AsnTypes.DEFINED_TYPE)
            .mapNotNull { AsnDefinedTypeReference(it).resolve() }
            .toSet()
        for (typeAssignment in typeAssignments) {
            if (typeAssignment in used) continue
            val nameElement = AsnTypeAssignmentSupport.nameElementOf(typeAssignment) ?: continue
            holder.newAnnotation(
                HighlightSeverity.WEAK_WARNING,
                AsnBundle.message("annotator.type-assignment.unused", nameElement.text),
            ).range(nameElement)
                .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
                .withFix(AsnRemoveUnusedDeclarationFix(typeAssignment))
                .create()
        }
    }

    /**
     * Checks that the name of [typeAssignment] is no word of a builtin type: `INTEGER ::= BOOLEAN` would name a type
     * the parser can never tell from the builtin one.
     */
    private fun checkTypeAssignmentName(typeAssignment: PsiElement, holder: AnnotationHolder) {
        val nameElement = AsnTypeAssignmentSupport.nameElementOf(typeAssignment) ?: return
        if (nameElement.text !in BUILTIN_TYPE_WORDS) return
        holder.newAnnotation(
            HighlightSeverity.ERROR,
            AsnBundle.message("annotator.type-assignment.name.reserved", nameElement.text),
        ).range(nameElement).create()
    }

    /**
     * Checks a `definedType` (X.680 clause 16.1, e.g. the "Color" in "x Color ::= red"): an unresolved name (no type
     * assignment of that name in the same module) is shown in red letters, like an unresolved symbol; a name that
     * resolves but whose chain of type assignments never ends in a type that is written out is a real error, shown with
     * the default error underline. A resolved name is colored by the [AsnNameHighlightingAnnotator].
     */
    private fun checkDefinedType(definedType: PsiElement, holder: AnnotationHolder) {
        if (AsnDefinedTypeReference(definedType).resolve() == null) {
            color(definedType, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
            return
        }
        val typeNotation = definedType.parent ?: return
        if (typeNotation.node?.elementType != AsnTypes.TYPE_NOTATION) return
        if (AsnTypeResolver.resolve(typeNotation).status != AsnTypeStatus.CYCLE) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.defined-type.cyclic"))
            .range(definedType)
            .create()
    }

    /**
     * Warns about a type assignment that has no finite value (X.680 clause 3.6.55): its recursion has no way out. A
     * warning only, since the specification states this in a note and leaves it to the author of the module.
     */
    private fun checkFiniteValue(typeAssignment: PsiElement, holder: AnnotationHolder) {
        if (AsnFiniteValueSupport.hasFiniteValue(typeAssignment)) return
        val name = AsnTypeAssignmentSupport.nameElementOf(typeAssignment) ?: return
        holder.newAnnotation(HighlightSeverity.WARNING, AsnBundle.message("annotator.type-assignment.no-finite-value"))
            .range(name)
            .create()
    }

    /**
     * Checks that the value of an open type matches the type written in front of it (X.681 clause 14.6).
     */
    private fun checkOpenTypeValue(openTypeValue: PsiElement, holder: AnnotationHolder) {
        val typeNotation = openTypeValue.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
        val valueNotation = openTypeValue.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return
        checkValueMatchesType(typeNotation, valueNotation, holder)
    }

    /**
     * Checks that every `valueAssignment` of [moduleBody] is referenced by at least one `definedValue` somewhere
     * in the same module (X.680 clause 13.9: a `DefinedValue` is the only way to use a value assignment by name,
     * e.g. as a bit position, an object identifier arc number, or a component's `DEFAULT`). An assignment with no
     * such usage is reported as unused, with a quickfix that removes it ([AsnRemoveUnusedDeclarationFix]).
     */
    private fun checkUnusedValueAssignments(moduleBody: PsiElement, holder: AnnotationHolder) {
        val valueAssignments = AsnDefinedValueSupport.valueAssignmentsOf(moduleBody)
        if (valueAssignments.isEmpty()) return
        val usedAssignments = definedValuesOf(moduleBody).mapNotNull { AsnDefinedValueReference(it).resolve() }.toSet()
        for (valueAssignment in valueAssignments) {
            if (valueAssignment in usedAssignments) continue
            val nameElement = valueAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: continue
            holder.newAnnotation(
                HighlightSeverity.WEAK_WARNING,
                AsnBundle.message("annotator.value-assignment.unused", nameElement.text),
            ).range(nameElement)
                .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
                .withFix(AsnRemoveUnusedDeclarationFix(valueAssignment))
                .create()
        }
    }

    /**
     * Checks that every `componentType` of [componentTypeList] has a unique name. The parser accepts any number
     * of components with any name, a duplicate is a semantic error checked here.
     */
    private fun checkComponentTypeListDuplicates(componentTypeList: PsiElement, holder: AnnotationHolder) {
        val seenNames = mutableSetOf<String>()
        for (componentType in AsnComponentTypeSupport.componentTypesOf(componentTypeList)) {
            val nameElement = componentType.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi
            if (nameElement != null && !seenNames.add(nameElement.text)) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message("annotator.component-type.name.duplicate"),
                ).range(nameElement).create()
            }
        }
    }

    /**
     * Checks that every `componentType` of [componentTypeList] (a `SEQUENCE`/`SET` field or a `CHOICE`
     * alternative, X.680 clauses 25.8/26.6/29.6) is referenced by at least one `namedValueRef`/`choiceValueRef`
     * within the component's own governing value assignment ([usageScopeOf]): the only scope such a
     * reference can ever resolve into, since the owning type notation is written inline exactly once. A component
     * with no such usage is reported as unused, with a quickfix that removes it ([AsnRemoveUnusedDeclarationFix]).
     */
    private fun checkUnusedComponentTypes(componentTypeList: PsiElement, holder: AnnotationHolder) {
        val componentTypes = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
        if (componentTypes.isEmpty()) return
        val scope = usageScopeOf(componentTypeList) ?: return
        val usedComponents = mutableSetOf<PsiElement>()
        for (namedValueRef in elementsOfType(scope, AsnTypes.NAMED_VALUE_REF)) {
            AsnNamedValueReference(namedValueRef).resolve()?.let(usedComponents::add)
        }
        for (choiceValueRef in elementsOfType(scope, AsnTypes.CHOICE_VALUE_REF)) {
            AsnChoiceValueReference(choiceValueRef).resolve()?.let(usedComponents::add)
        }
        for (componentRef in elementsOfType(scope, AsnTypes.CONSTRAINT_COMPONENT_REF)) {
            AsnConstraintComponentReference(componentRef).resolve()?.let(usedComponents::add)
        }
        for (componentType in componentTypes) {
            if (componentType in usedComponents) continue
            val nameElement = componentType.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: continue
            holder.newAnnotation(
                HighlightSeverity.WEAK_WARNING,
                AsnBundle.message("annotator.component-type.unused", nameElement.text),
            ).range(nameElement)
                .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
                .withFix(AsnRemoveUnusedDeclarationFix(componentType))
                .create()
        }
    }

    /**
     * Checks that a component has only one `OPTIONAL` or `DEFAULT`: every `componentOptionality` behind the first one is
     * reported, the grammar accepts them all.
     */
    private fun checkOptionalityRepeated(componentOptionality: PsiElement, holder: AnnotationHolder) {
        val repeated = generateSequence(componentOptionality.node?.treePrev) { it.treePrev }
            .any { it.elementType == AsnTypes.COMPONENT_OPTIONALITY }
        if (!repeated) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.component.optionality-repeated"))
            .range(componentOptionality)
            .create()
    }

    /**
     * Checks that `OPTIONAL`/`DEFAULT` (`componentOptionality`) is not used on a component of a `CHOICE` type.
     * X.680 clause 29.1's `NamedType` carries no `ComponentTypeOptionality`, unlike `SEQUENCE`/`SET`'s
     * `ComponentType` (clause 25.1), which allows it.
     */
    private fun checkOptionalityNotAllowedInChoice(componentOptionality: PsiElement, holder: AnnotationHolder) {
        val componentTypeList = componentOptionality.parent?.parent ?: return
        if (componentTypeList.node?.elementType != AsnTypes.COMPONENT_TYPE_LIST) return
        if (!AsnComponentTypeSupport.isOwnerChoice(componentTypeList)) return
        holder.newAnnotation(
            HighlightSeverity.ERROR,
            AsnBundle.message("annotator.component-type.optionality-not-allowed-in-choice"),
        ).range(componentOptionality).create()
    }

    /**
     * Checks that a `DEFAULT` value given on a component matches that component's own declared type (X.680
     * clauses 25.1/26.1: a `ComponentType` is either mandatory, `OPTIONAL`, or carries a `DEFAULT` value of its
     * own type), the same check [checkValueMatchesType] applies to a value assignment's top level value.
     * Dispatched on the whole `componentOptionality` so [AsnComponentTypeSupport.governingTypeNotation] can reach
     * the owning `componentType`'s type notation. `OPTIONAL` has no value notation child and is silently
     * skipped. A `CHOICE` component's `DEFAULT` is already reported separately by
     * [checkOptionalityNotAllowedInChoice]; checking its value here too is harmless, not redundant noise, since
     * clause 29.1 forbids the whole construct regardless of whether the value itself would match.
     */
    private fun checkComponentDefaultValueType(componentOptionality: PsiElement, holder: AnnotationHolder) {
        val valueNotation = componentOptionality.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return
        val typeNotation = AsnComponentTypeSupport.governingTypeNotation(valueNotation) ?: return
        checkValueMatchesType(typeNotation, valueNotation, holder)
    }

    /**
     * Checks that every `namedValue` of [namedValueList] has a unique name (X.680 clauses 25.8/26.6). The parser
     * accepts any number of named values with any name, a duplicate is a semantic error checked here, the same
     * pattern as [checkComponentTypeListDuplicates]/[checkNamedBitList].
     */
    private fun checkNamedValueListDuplicates(namedValueList: PsiElement, holder: AnnotationHolder) {
        val seenNames = mutableSetOf<String>()
        for (namedValue in AsnComponentTypeSupport.namedValuesOf(namedValueList)) {
            val ref = namedValue.node?.findChildByType(AsnTypes.NAMED_VALUE_REF)?.psi ?: continue
            if (!seenNames.add(ref.text)) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-value.name.duplicate"))
                    .range(ref)
                    .create()
            }
        }
    }

    /**
     * Checks that [namedValueList] gives a value for every mandatory component (no `OPTIONAL`/`DEFAULT`) of the
     * componentTypeList of its governing `SEQUENCE`/`SET` type notation (X.680 clauses 25.1/26.1: only
     * `OPTIONAL`/`DEFAULT` components may be omitted from a value). Not checked for any other owning type: a
     * `CHOICE` has no concept of a missing component ([AsnComponentTypeSupport.isOwnerSequenceOrSet]), and a
     * mismatched owning type already gets its own diagnostic from [checkNamedValueRef]. Offers a quickfix that
     * inserts every missing component with a placeholder value, recursing into a missing `SEQUENCE`/`SET`/
     * `CHOICE` component's own mandatory sub-components ([AsnAddMissingMandatoryComponentsFix]).
     */
    private fun checkMissingMandatoryComponents(namedValueList: PsiElement, holder: AnnotationHolder) {
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfNamedValueList(namedValueList) ?: return
        if (!AsnComponentTypeSupport.isOwnerSequenceOrSet(componentTypeList)) return
        val presentNames = AsnComponentTypeSupport.namedValuesOf(namedValueList)
            .mapNotNull { it.node?.findChildByType(AsnTypes.NAMED_VALUE_REF)?.psi?.text }
            .toSet()
        val missing = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
            .filter { AsnComponentTypeSupport.isMandatory(it) && AsnComponentTypeSupport.nameOf(it) !in presentNames }
        if (missing.isEmpty()) return
        val names = missing.mapNotNull { AsnComponentTypeSupport.nameOf(it) }
        holder.newAnnotation(
            HighlightSeverity.ERROR,
            AsnBundle.message("annotator.named-value-list.missing-mandatory", names.joinToString(", ")),
        ).range(namedValueList)
            .withFix(AsnAddMissingMandatoryComponentsFix(namedValueList, missing))
            .create()
    }

    /**
     * Checks a usage site reference to a named value (`{ name "Max", age 42 }`'s "name"/"age", X.680 clauses
     * 25.8/26.6): an unresolved name (not declared in the componentTypeList of the value's own type notation) is
     * shown in red letters, like an unresolved symbol; a name that resolves but whose own type notation is not
     * `SEQUENCE`/`SET` is a real error, shown with the default error underline. The resolved name's own value is
     * checked separately, by [checkNamedValue]: the platform only allows an annotation's range to lie inside the
     * element currently being annotated, and the value notation here is a sibling of this reference, not a sub
     * range of it.
     */
    private fun checkNamedValueRef(namedValueRef: PsiElement, holder: AnnotationHolder) {
        val reference = AsnNamedValueReference(namedValueRef)
        if (reference.isListElement()) {
            checkElementName(namedValueRef, reference, holder)
            return
        }
        if (!reference.isOwnerSequenceOrSet()) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-value.wrong-kind"))
                .range(namedValueRef)
                .create()
            return
        }
        if (reference.resolve() == null) {
            color(namedValueRef, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
        }
    }

    /**
     * Checks the name in front of an element of a `SEQUENCE OF`/`SET OF` value (`{ port 80 }`): a name on an element
     * type that has none is an error, a name other than the declared one is shown as unresolved.
     */
    private fun checkElementName(
        namedValueRef: PsiElement,
        reference: AsnNamedValueReference,
        holder: AnnotationHolder,
    ) {
        val valueList = namedValueRef.parent?.parent ?: return
        val typeNotation = AsnCollectionTypeSupport.ownerTypeNotationOfValueList(valueList) ?: return
        if (AsnCollectionTypeSupport.namedElementOf(typeNotation) == null) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.value-list.element-unnamed"))
                .range(namedValueRef)
                .create()
        } else if (reference.resolve() == null) {
            color(namedValueRef, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
        }
    }

    /**
     * Checks that every unnamed element of [valueList] matches the element type of its `SEQUENCE OF`/`SET OF` type;
     * named elements are checked by [checkNamedValue].
     */
    private fun checkValueList(valueList: PsiElement, holder: AnnotationHolder) {
        val elementType = AsnCollectionTypeSupport.elementTypeNotationOfValueList(valueList) ?: return
        for (value in AsnCollectionTypeSupport.valuesOf(valueList)) {
            checkValueMatchesType(elementType, value, holder)
        }
    }

    /**
     * Checks that a `namedValue`'s own value matches its resolved component's declared type, the same check
     * [checkValueMatchesType] applies to a value assignment's top level value - dispatched on the whole
     * `namedValue` (not the `namedValueRef`, see [checkNamedValueRef]) so the annotation's range, the value
     * notation, lies inside the element actually being annotated.
     */
    private fun checkNamedValue(namedValue: PsiElement, holder: AnnotationHolder) {
        val valueNotation = namedValue.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return
        val typeNotation = AsnComponentTypeSupport.governingTypeNotation(valueNotation) ?: return
        checkValueMatchesType(typeNotation, valueNotation, holder)
    }

    /**
     * Checks a usage site reference to a chosen `CHOICE` alternative (`telephone: "0123456789"`'s "telephone",
     * X.680 clause 29.6): an unresolved name (not declared in the componentTypeList of the value's own type
     * notation) is shown in red letters, like an unresolved symbol; a name that resolves but whose own type
     * notation is not `CHOICE` is a real error, shown with the default error underline. The resolved name's own
     * value is checked separately, by [checkChoiceValue], for the same reason as [checkNamedValueRef]/
     * [checkNamedValue].
     */
    private fun checkChoiceValueRef(choiceValueRef: PsiElement, holder: AnnotationHolder) {
        val reference = AsnChoiceValueReference(choiceValueRef)
        if (!reference.isOwnerChoice()) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.choice-value.wrong-kind"))
                .range(choiceValueRef)
                .create()
            return
        }
        if (reference.resolve() == null) {
            color(choiceValueRef, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
        }
    }

    /**
     * Checks that a `choiceValue`'s own value matches its resolved alternative's declared type, the same check
     * [checkValueMatchesType] applies to a value assignment's top level value - dispatched on the whole
     * `choiceValue` (not the `choiceValueRef`, see [checkChoiceValueRef]) so the annotation's range, the value
     * notation, lies inside the element actually being annotated.
     */
    private fun checkChoiceValue(choiceValue: PsiElement, holder: AnnotationHolder) {
        val choiceValueRef = choiceValue.node?.findChildByType(AsnTypes.CHOICE_VALUE_REF)?.psi ?: return
        val componentType = AsnChoiceValueReference(choiceValueRef).resolve() ?: return
        val componentTypeNotation = componentType.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
        val valueNotation = choiceValue.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return
        checkValueMatchesType(componentTypeNotation, valueNotation, holder)
    }

    /**
     * Reports a structure (`SEQUENCE`, `SET`, `CHOICE`) that is written out as the type of [valueAssignment] with a weak
     * warning on its keyword: a structure should be defined as a type of its own. The quickfix
     * [AsnExtractTypeFix] does that; the intention of the same action is not offered there. A type that is a reference,
     * `SEQUENCE OF`/`SET OF` or no structure at all is not reported.
     */
    private fun checkInlineStructure(valueAssignment: PsiElement, holder: AnnotationHolder) {
        val range = AsnExtractTypeSupport.structureRangeOf(valueAssignment) ?: return
        if (!AsnExtractTypeSupport.isExtractable(valueAssignment)) return
        val keyword = valueAssignment.containingFile?.text?.substring(range.startOffset, range.endOffset) ?: return
        holder.newAnnotation(
            HighlightSeverity.WEAK_WARNING,
            AsnBundle.message("annotator.value-assignment.structure-inline", keyword),
        ).range(range)
            .withFix(AsnExtractTypeFix(valueAssignment))
            .create()
    }

    /**
     * Checks that the value of [valueAssignment] matches the value category of its declared type.
     */
    private fun checkValueAssignmentType(valueAssignment: PsiElement, holder: AnnotationHolder) {
        val typeNotation = valueAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return
        val valueNotation = valueAssignment.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return
        checkValueMatchesType(typeNotation, valueNotation, holder)
    }

    /**
     * Checks that [valueNotation] matches the value category of [typeNotation] ([AsnBuiltinType.valueCategory]).
     * Reused for a value assignment's own top level value, a component's own `DEFAULT` value
     * ([checkComponentDefaultValueType]) and, recursively, for a `namedValue`/`choiceValue` inside a
     * `SEQUENCE`/`SET`/`CHOICE` value, checked against whichever `componentType` its
     * `namedValueRef`/`choiceValueRef` resolved to ([checkNamedValueRef]/[checkChoiceValueRef]). A type that names
     * a type assignment is followed to the type at the end of the chain. A type that is not a builtin type, an
     * unresolved or cyclic type, or a builtin type without a value category (e.g. `EXTERNAL` or `DATE`), is not
     * checked: its value is accepted as written. A missing value is not checked either, it is already reported
     * as a pinned parser error.
     */
    private fun checkValueMatchesType(typeNotation: PsiElement, valueNotation: PsiElement, holder: AnnotationHolder) {
        val type = AsnTypeResolver.builtinTypeOf(typeNotation) ?: return
        if (!AsnValueTypeSupport.isMismatch(type, valueNotation)) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.value.type-mismatch"))
            .range(valueNotation)
            .create()
    }

    /**
     * Every descendant of [scope] whose own element type is exactly [elementType], e.g. every `definedValue` or
     * `namedValueRef` usage site in a module/value assignment, reused by the `checkUnusedXxx` methods to find
     * every usage site that could resolve to one of their declarations.
     */
    private fun elementsOfType(scope: PsiElement, elementType: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(scope) { it.node?.elementType == elementType }.toList()

    /**
     * Every usage site of a value assignment inside [scope]: each `definedValue`, and each bare name value that
     * resolves to a value assignment rather than to an enumeration item ([AsnEnumeratedValueReference]).
     */
    private fun definedValuesOf(scope: PsiElement): List<PsiElement> =
        elementsOfType(scope, AsnTypes.DEFINED_VALUE) + elementsOfType(scope, AsnTypes.ENUMERATED_VALUE_REF)
            .filter { AsnEnumeratedValueReference(it).resolve()?.node?.elementType == AsnTypes.VALUE_ASSIGNMENT }

    /**
     * The widest scope any usage site reference into the declaration [element] stands in can ever resolve from,
     * reused by the `checkUnusedXxx` methods below: the nearest ancestor `valueAssignment`, since its type notation
     * is written inline exactly once and only its own value refers into it. For a `typeAssignment` it is the whole
     * module body, since every value of the module may be typed by it, also through further type assignments.
     * `null` if [element] is not inside an assignment.
     */
    private fun usageScopeOf(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null) {
            when (current.node?.elementType) {
                AsnTypes.VALUE_ASSIGNMENT -> return current
                AsnTypes.TYPE_ASSIGNMENT -> return current.parent ?: current
            }
            current = current.parent
        }
        return null
    }

    /**
     * A token with no construct of its own: either directly below the file (`junkToken`, text in front of or
     * between modules) or directly below a module's body (`assignmentJunk`, a token that cannot start a value
     * assignment, e.g. a stray `,`). Both grammar rules are private and unpinned, so such a token is accepted by
     * the parser without an error of its own; this is where that leniency gets its diagnostic.
     */
    private fun isStrayToken(element: PsiElement): Boolean {
        val parent = element.parent ?: return false
        if (parent !is PsiFile && parent.node?.elementType != AsnTypes.MODULE_BODY) return false
        return element.firstChild == null &&
                element !is PsiWhiteSpace &&
                element !is PsiComment &&
                element !is PsiErrorElement
    }

    private companion object {
        /** Every single word a builtin type phrase consists of, e.g. `OCTET` and `STRING`. */
        val BUILTIN_TYPE_WORDS: Set<String> by lazy { AsnBuiltinType.entries.flatMap { it.phrase.split(' ') }.toSet() }

        /** The elements whose leading `IDENTIFIER` declares a name. */
        val DECLARING_PARENTS = setOf(
            AsnTypes.VALUE_ASSIGNMENT, AsnTypes.COMPONENT_TYPE, AsnTypes.NAMED_TYPE, AsnTypes.ENUMERATION_ITEM,
            AsnTypes.NAMED_BIT,
        )
    }

    /**
     * Checks the spelling of the name of a declaration, which the parser accepts in any spelling (skill `parser`): the
     * name of a type assignment must start with an uppercase letter (X.680 clause 12.2), the name of a value
     * assignment, a component, an enumeration item or a named bit with a lowercase one (clause 12.4). Both come with a
     * quickfix that renames the name.
     */
    private fun checkNameSpelling(element: PsiElement, holder: AnnotationHolder) {
        val type = element.node?.elementType
        if (type != AsnTypes.UPPER_REFERENCE && type != AsnTypes.IDENTIFIER) return
        val parent = element.parent?.node?.elementType
        val first = element.text.firstOrNull() ?: return
        when (type) {
            AsnTypes.UPPER_REFERENCE -> if (
                (parent == AsnTypes.TYPE_ASSIGNMENT || parent == AsnTypes.CLASS_ASSIGNMENT) && first.isLowerCase()
            ) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.type-assignment.name.lowercase"))
                    .range(element)
                    .withFix(AsnCapitalizeTypeNameFix(element))
                    .create()
            }

            AsnTypes.IDENTIFIER -> if (parent in DECLARING_PARENTS && first.isUpperCase()) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.name.uppercase"))
                    .range(element)
                    .withFix(AsnLowercaseNameFix(element))
                    .create()
            }
        }
    }

    private fun color(element: PsiElement, holder: AnnotationHolder, key: TextAttributesKey) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(element)
            .textAttributes(key)
            .create()
    }

    /**
     * Checks that a place which takes a whole number (the bit number of a named bit, the value of an enumeration item, the
     * number of an arc of an object identifier) has no real number such as `1.5`. The parser accepts every form of a
     * number there.
     */
    private fun checkWholeNumber(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.findChildByType(AsnTypes.REAL_NUMBER) == null) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.number.not-whole"))
            .range(element)
            .create()
    }

    /**
     * Checks that the number of an arc of an object identifier (X.680 clause 32.3, a `number`) is not negative; the parser
     * accepts a sign there.
     */
    private fun checkArcNumber(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.findChildByType(AsnTypes.MINUS) == null) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.oid.number.negative"))
            .range(element)
            .create()
    }

    private fun checkNumber(element: PsiElement, holder: AnnotationHolder) {
        val text = element.text
        if (text.length > 1 && text.startsWith('0')) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.number.leading-zero"))
                .range(element)
                .create()
        }
    }

    /**
     * Reports every zero with a minus sign (`-0`) that is a direct child of [parent]: the sign has no effect. A weak
     * warning on both tokens with a quickfix that removes the minus sign. It is checked at the element that holds both
     * tokens, since an annotation must lie inside the element it is made for. The minus sign belongs to the number if
     * it stands directly in front of it (whitespace and comments aside).
     */
    private fun checkNegativeZeros(parent: PsiElement, holder: AnnotationHolder) {
        var child = parent.firstChild
        while (child != null) {
            if (child.node?.elementType == AsnTypes.MINUS) {
                var zero = child.nextSibling
                while (zero is PsiWhiteSpace || zero is PsiComment) zero = zero.nextSibling
                if (zero?.node?.elementType == AsnTypes.NUMBER && zero.text.all { it == '0' }) {
                    holder.newAnnotation(HighlightSeverity.WEAK_WARNING, AsnBundle.message("annotator.number.negative-zero"))
                        .range(child.textRange.union(zero.textRange))
                        .withFix(AsnRemoveMinusFix(child))
                        .create()
                }
            }
            child = child.nextSibling
        }
    }

    /**
     * The parser accepts the defaults of the module header in any order and number. Here the required order
     * (encoding reference, tag default, extension default) and the uniqueness is checked.
     */
    private fun checkHeaderDefaults(module: PsiElement, holder: AnnotationHolder) {
        val seen = mutableSetOf<Int>()
        var highestRank = -1
        var child = module.firstChild
        while (child != null) {
            val rank = rankOf(child)
            if (rank != null) {
                if (!seen.add(rank)) {
                    holder.newAnnotation(
                        HighlightSeverity.ERROR,
                        AsnBundle.message("annotator.module.default.duplicate"),
                    ).range(child).create()
                } else if (rank < highestRank) {
                    holder.newAnnotation(
                        HighlightSeverity.ERROR,
                        AsnBundle.message("annotator.module.default.order"),
                    ).range(child).create()
                }
                highestRank = maxOf(highestRank, rank)
            }
            child = child.nextSibling
        }
    }

    private fun rankOf(element: PsiElement): Int? = when (element.node?.elementType) {
        AsnTypes.ENCODING_REFERENCE_DEFAULT -> 0
        AsnTypes.TAG_DEFAULT -> 1
        AsnTypes.EXTENSION_DEFAULT -> 2
        else -> null
    }

    /**
     * Checks that every named bit of [namedBitList] has a unique name and a unique bit number. The parser accepts
     * any number of named bits with any name or number, duplicates are a semantic error checked here.
     */
    private fun checkNamedBitList(namedBitList: PsiElement, holder: AnnotationHolder) {
        val seenNames = mutableSetOf<String>()
        val seenNumbers = mutableSetOf<String>()
        for (namedBit in AsnNamedBitSupport.namedBitsOf(namedBitList)) {
            val nameElement = namedBit.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi
            if (nameElement != null && !seenNames.add(nameElement.text)) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-bit.name.duplicate"))
                    .range(nameElement)
                    .create()
            }
            val numberElement = namedBit.node?.findChildByType(AsnTypes.BIT_NUMBER)?.psi
            if (numberElement != null && numberElement.node.findChildByType(AsnTypes.MINUS) != null) {
                // X.680 clause 22.1: the bit number is a plain number, a SignedNumber is not allowed here.
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-bit.number.negative"))
                    .range(numberElement)
                    .create()
            }
            if (numberElement != null && !seenNumbers.add(numberElement.text.filterNot { it.isWhitespace() })) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-bit.number.duplicate"))
                    .range(numberElement)
                    .create()
            }
        }
    }

    /**
     * Checks that every `namedBit` of [namedBitList] is referenced by at least one `namedBitValueRef` within the
     * named bit's own governing value assignment ([usageScopeOf]): the only scope such a reference
     * can ever resolve from, since the owning `BIT STRING` type notation is written inline exactly once. A named
     * bit with no such usage is reported as unused, with a quickfix that removes it
     * ([AsnRemoveUnusedDeclarationFix]).
     */
    private fun checkUnusedNamedBits(namedBitList: PsiElement, holder: AnnotationHolder) {
        val namedBits = AsnNamedBitSupport.namedBitsOf(namedBitList)
        if (namedBits.isEmpty()) return
        val scope = usageScopeOf(namedBitList) ?: return
        val usedBits = elementsOfType(scope, AsnTypes.NAMED_BIT_VALUE_REF)
            .mapNotNull { AsnNamedBitValueReference(it).resolve() }
            .toSet()
        for (namedBit in namedBits) {
            if (namedBit in usedBits) continue
            val nameElement = namedBit.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: continue
            holder.newAnnotation(
                HighlightSeverity.WEAK_WARNING,
                AsnBundle.message("annotator.named-bit.unused", nameElement.text),
            ).range(nameElement)
                .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
                .withFix(AsnRemoveUnusedDeclarationFix(namedBit))
                .create()
        }
    }

    /**
     * Checks a usage site reference to a named bit (`{ urgent, active }`): an unresolved name (not declared in
     * the named bit list of the value's own type notation) is shown in red letters, like an unresolved symbol;
     * a name that resolves but whose own type notation is not a `BIT STRING` is a real error, shown with the
     * default error underline. Nothing is checked if the value's type cannot be determined.
     */
    private fun checkNamedBitValueRef(namedBitValueRef: PsiElement, holder: AnnotationHolder) {
        if (AsnNamedBitSupport.ownerTypeNotation(namedBitValueRef) == null) return
        val reference = AsnNamedBitValueReference(namedBitValueRef)
        if (!reference.isOwnerBitString()) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.named-bit.wrong-kind"))
                .range(namedBitValueRef)
                .create()
            return
        }
        if (reference.resolve() == null) {
            color(namedBitValueRef, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
        }
    }

    /**
     * Checks that every enumeration item of [enumerationItemList] has a unique name and, if given, a unique
     * explicit value, and that the list declares at least one item. The parser accepts any number of items
     * (including, after a pinned error of its own, zero) with any name or value; duplicates and an empty list are
     * a semantic error checked here. X.680 clause 20.1's `Enumeration` is recursively defined as at least one
     * `EnumerationItem`, so `{ }` is just as invalid as no list at all ([checkEnumeratedHasItemList]). An item
     * without an explicit value is not checked against the others: X.680 clause 20 assigns it an automatic value
     * that never collides with an explicit one.
     */
    private fun checkEnumerationItemList(enumerationItemList: PsiElement, holder: AnnotationHolder) {
        val items = AsnEnumerationSupport.enumerationItemsOf(enumerationItemList)
        if (items.isEmpty()) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.enumeration-item.list-empty"))
                .range(enumerationItemList)
                .create()
            return
        }
        val seenNames = mutableSetOf<String>()
        val seenValues = mutableSetOf<String>()
        for (enumerationItem in items) {
            val nameElement = enumerationItem.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi
            if (nameElement != null && !seenNames.add(nameElement.text)) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message("annotator.enumeration-item.name.duplicate"),
                ).range(nameElement).create()
            }
            val valueElement = enumerationItem.node?.findChildByType(AsnTypes.ENUMERATION_VALUE)?.psi
            if (valueElement != null && !seenValues.add(valueElement.text.filterNot { it.isWhitespace() })) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message("annotator.enumeration-item.value.duplicate"),
                ).range(valueElement).create()
            }
        }
    }

    /**
     * Checks that every `enumerationItem` of [enumerationItemList] is referenced by at least one
     * `enumeratedValueRef` within the item's own governing value assignment ([usageScopeOf]): the
     * only scope such a reference can ever resolve from, since the owning `ENUMERATED` type notation is written
     * inline exactly once. An item with no such usage is reported as unused, with a quickfix that removes it
     * ([AsnRemoveUnusedDeclarationFix]).
     */
    private fun checkUnusedEnumerationItems(enumerationItemList: PsiElement, holder: AnnotationHolder) {
        val items = AsnEnumerationSupport.enumerationItemsOf(enumerationItemList)
        if (items.isEmpty()) return
        val scope = usageScopeOf(enumerationItemList) ?: return
        val usedItems = elementsOfType(scope, AsnTypes.ENUMERATED_VALUE_REF)
            .mapNotNull { AsnEnumeratedValueReference(it).resolve() }
            .toSet()
        for (item in items) {
            if (item in usedItems) continue
            val nameElement = item.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi ?: continue
            holder.newAnnotation(
                HighlightSeverity.WEAK_WARNING,
                AsnBundle.message("annotator.enumeration-item.unused", nameElement.text),
            ).range(nameElement)
                .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
                .withFix(AsnRemoveUnusedDeclarationFix(item))
                .create()
        }
    }

    /**
     * Checks a value written as a bare name (`x ENUMERATED { yes, no } ::= no`, `DEFAULT maxAge`): a name that is
     * neither an enumeration item of the value's own type nor a value assignment of the module is shown in red
     * letters, like an unresolved symbol; a value reference whose own type does not fit the expected type is a real
     * error, shown with the default error underline. Nothing is checked if the expected type cannot be determined.
     */
    private fun checkEnumeratedValueRef(enumeratedValueRef: PsiElement, holder: AnnotationHolder) {
        val expectedType = AsnEnumerationSupport.ownerTypeNotation(enumeratedValueRef)
        // A constraint may imply a type that is not written anywhere, e.g. the INTEGER of SIZE.
        val impliedType = if (expectedType == null) {
            AsnConstraintSupport.builtinTypeOfReference(enumeratedValueRef) ?: return
        } else {
            null
        }
        val target = AsnEnumeratedValueReference(enumeratedValueRef).resolve()
        if (target == null) {
            color(enumeratedValueRef, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
            return
        }
        if (target.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) return
        val compatible = if (expectedType != null) {
            isCompatibleValue(expectedType, target)
        } else {
            val actual = target.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
                ?.let(AsnConstraintSupport::builtinTypeOf)
            actual == null || impliedType?.isAssignableFrom(actual) != false
        }
        if (compatible) return
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.value-reference.wrong-kind"))
            .range(enumeratedValueRef)
            .create()
    }

    /**
     * Whether the value of [valueAssignment] may be used where a value of [expectedType] is required
     * ([isCompatibleType]).
     */
    private fun isCompatibleValue(expectedType: PsiElement, valueAssignment: PsiElement): Boolean {
        val actualType = valueAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return true
        return isCompatibleType(expectedType, actualType)
    }

    /**
     * Whether both type notations have the same builtin type, or both are character string types; for
     * `SEQUENCE OF`/`SET OF` the element types have to be compatible as well. A type that is not a builtin type, or one
     * whose values are not checked ([AsnBuiltinType.valueCategory]), is accepted.
     */
    private fun isCompatibleType(expectedType: PsiElement, actualType: PsiElement): Boolean {
        val expected = AsnTypeResolver.builtinTypeOf(expectedType) ?: return true
        if (expected.valueCategory == null) return true
        val actual = AsnTypeResolver.builtinTypeOf(actualType) ?: return true
        if (!expected.isAssignableFrom(actual)) return false
        if (!expected.isCollection) return true
        val expectedElement = AsnCollectionTypeSupport.elementTypeNotationOf(expectedType) ?: return true
        val actualElement = AsnCollectionTypeSupport.elementTypeNotationOf(actualType) ?: return true
        return isCompatibleType(expectedElement, actualElement)
    }

    /**
     * Checks a `definedValue` (X.680 clause 13.9, e.g. the "x" in "name(x)"): an unresolved name (no value
     * assignment of that name in the same module) is shown in red letters, like an unresolved symbol; a name
     * that resolves but whose own declared type is not `INTEGER` is a real error, shown with the default error
     * underline (clauses 19.5/22.3/32.3 require the referenced value to be of type `INTEGER`).
     */
    private fun checkDefinedValue(definedValue: PsiElement, holder: AnnotationHolder) {
        val reference = AsnDefinedValueReference(definedValue)
        if (reference.resolve() == null) {
            color(definedValue, holder, AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
            return
        }
        if (!reference.isTargetInteger()) {
            holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.defined-value.wrong-kind"))
                .range(definedValue)
                .create()
        }
    }
}
