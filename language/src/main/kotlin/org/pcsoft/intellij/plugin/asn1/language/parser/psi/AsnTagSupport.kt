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
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedValueReference
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagClass
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagValue
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue
import java.math.BigInteger

/**
 * Null-safe PSI queries around tagged types (ITU-T X.680 (07/2002) clause 30, e.g.
 * `[APPLICATION 5] IMPLICIT INTEGER`) and the tag default of a module (clause 12). The tags of a type are direct `tag`
 * children of its `typeNotation`, the first one is the outermost. Works on incomplete trees: every query answers
 * `null`, an empty list or `false` instead of failing when the expected structure is not there.
 */
object AsnTagSupport {
    private val CLASS_TOKENS = mapOf(
        AsnTypes.UNIVERSAL_KEYWORD to AsnTagClass.UNIVERSAL,
        AsnTypes.APPLICATION_KEYWORD to AsnTagClass.APPLICATION,
        AsnTypes.PRIVATE_KEYWORD to AsnTagClass.PRIVATE,
    )

    private val MODE_TOKENS = mapOf(
        AsnTypes.EXPLICIT to AsnTagMode.EXPLICIT,
        AsnTypes.IMPLICIT to AsnTagMode.IMPLICIT,
    )

    private val DEFAULT_TOKENS = mapOf(
        AsnTypes.EXPLICIT to AsnTagDefault.EXPLICIT,
        AsnTypes.IMPLICIT to AsnTagDefault.IMPLICIT,
        AsnTypes.AUTOMATIC to AsnTagDefault.AUTOMATIC,
    )

    // ---------------------------------------------------------------------------------------------------------
    // A single tag
    // ---------------------------------------------------------------------------------------------------------

    /**
     * Every `tag` of [typeNotation], from the outermost to the innermost one.
     */
    fun tagsOf(typeNotation: PsiElement): List<PsiElement> =
        typeNotation.children.filter { it.node?.elementType == AsnTypes.TAG }

    /**
     * The class keyword of [tag] (`UNIVERSAL`, `APPLICATION` or `PRIVATE`), `null` for the context-specific class.
     */
    fun classTokenOf(tag: PsiElement): PsiElement? =
        tag.node?.getChildren(null)?.firstOrNull { it.elementType in CLASS_TOKENS }?.psi

    /**
     * The class of [tag].
     */
    fun classOf(tag: PsiElement): AsnTagClass =
        classTokenOf(tag)?.node?.elementType?.let { CLASS_TOKENS[it] } ?: AsnTagClass.CONTEXT_SPECIFIC

    /**
     * The `IMPLICIT` or `EXPLICIT` keyword behind [tag], `null` if none is written.
     */
    fun modeTokenOf(tag: PsiElement): PsiElement? =
        tag.node?.getChildren(null)?.firstOrNull { it.elementType in MODE_TOKENS }?.psi

    /**
     * The mode written behind [tag], `null` if none is written.
     */
    fun writtenModeOf(tag: PsiElement): AsnTagMode? = modeTokenOf(tag)?.node?.elementType?.let { MODE_TOKENS[it] }

    /**
     * The `-` in front of the number of [tag], `null` if there is none (X.680 (07/2002) clause 30.2 forbids it).
     */
    fun minusOf(tag: PsiElement): PsiElement? = tag.node?.findChildByType(AsnTypes.MINUS)?.psi

    /**
     * The number literal of [tag], `null` if the number is a value reference or missing.
     */
    fun numberTokenOf(tag: PsiElement): PsiElement? = tag.node?.findChildByType(AsnTypes.NUMBER)?.psi

    /**
     * The `definedValue` used as the number of [tag], `null` if the number is a literal or missing.
     */
    fun definedValueOf(tag: PsiElement): PsiElement? = tag.node?.findChildByType(AsnTypes.DEFINED_VALUE)?.psi

    /**
     * The number of [tag]: the literal (negative behind a `-`) or the value of the referenced `INTEGER` value
     * assignment. `null` if it is missing, not resolvable or not an integer.
     */
    fun numberOf(tag: PsiElement): BigInteger? {
        numberTokenOf(tag)?.let { number ->
            val value = number.text.toBigIntegerOrNull() ?: return null
            return if (minusOf(tag) != null) value.negate() else value
        }
        val definedValue = definedValueOf(tag) ?: return null
        val reference = AsnDefinedValueReference(definedValue)
        if (!reference.isTargetInteger()) return null
        val target = reference.resolve() ?: return null
        val typeNotation = target.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
        val valueNotation = target.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return null
        val value = AsnValueEvaluator.evaluate(valueNotation, AsnConstraintSupport.governorOfType(typeNotation))
        val numeric = value as? AsnValue.Numeric ?: return null
        if (numeric.rank != 0) return null
        return try {
            numeric.value.toBigIntegerExact()
        } catch (_: ArithmeticException) {
            null
        }
    }

    /**
     * Whether the number of [tag] is known to be negative (X.680 (07/2002) clause 30.2).
     */
    fun isNumberNegative(tag: PsiElement): Boolean = numberOf(tag)?.let { it.signum() < 0 } ?: false

    /**
     * The tag [tag] stands for, `null` if its number cannot be determined.
     */
    fun valueOf(tag: PsiElement): AsnTagValue? = numberOf(tag)?.let { AsnTagValue(classOf(tag), it) }

    /**
     * The `typeNotation` [tag] belongs to.
     */
    fun typeNotationOf(tag: PsiElement): PsiElement? =
        tag.parent?.takeIf { it.node?.elementType == AsnTypes.TYPE_NOTATION }

    /**
     * Whether the type behind [tag] is an untagged `CHOICE`: no further tag follows it and the type is `CHOICE`. This is
     * the type the rules of X.680 (07/2002) clauses 30.6 c) and 30.8 look at; a further tag in between makes it a
     * tagged type, so `[0] IMPLICIT [1] CHOICE { ... }` is allowed.
     */
    fun isUntaggedChoiceBehind(tag: PsiElement): Boolean {
        val typeNotation = typeNotationOf(tag) ?: return false
        if (tagsOf(typeNotation).lastOrNull() != tag) return false
        return isChoiceWithoutFurtherTags(typeNotation)
    }

    /**
     * Whether [typeNotation] is a `CHOICE`, written out or named by a type assignment, that has no tag besides the
     * ones of [typeNotation] itself: a type assignment of the chain that is tagged makes it a tagged type.
     */
    private fun isChoiceWithoutFurtherTags(typeNotation: PsiElement): Boolean {
        val resolved = AsnTypeResolver.resolve(typeNotation)
        return resolved.status == AsnTypeStatus.RESOLVED &&
                AsnConstraintSupport.builtinTypeOf(resolved.target) == AsnBuiltinType.CHOICE &&
                resolved.chain.drop(1).all { tagsOf(it).isEmpty() }
    }

    /**
     * Whether [typeNotation] is a tagged type as it is written: it has a tag of its own. A name that refers to a type
     * assignment with a tag is not tagged here, the automatic tagging of X.680 looks at the notation of the
     * components only.
     */
    fun isTagged(typeNotation: PsiElement): Boolean = tagsOf(typeNotation).isNotEmpty()

    /**
     * The mode [tag] has without a written `IMPLICIT`/`EXPLICIT`, by the tag default of its module and the type behind
     * it (X.680 (07/2002) clause 30.6 b and c).
     */
    fun impliedModeOf(tag: PsiElement): AsnTagMode =
        effectiveTagDefaultOf(tag).impliedMode(requiresExplicitTag(tag))

    /**
     * Whether the type behind [tag] can only be tagged explicitly: an untagged `CHOICE` ([isUntaggedChoiceBehind]) or
     * an untagged open type ([isUntaggedOpenTypeBehind]).
     */
    fun requiresExplicitTag(tag: PsiElement): Boolean =
        isUntaggedChoiceBehind(tag) || isUntaggedOpenTypeBehind(tag)

    /**
     * Whether the type behind [tag] is an untagged open type (X.681 clause 14.2): no further tag follows it and the
     * type, written out or named by type assignments, is a type field of a class.
     */
    fun isUntaggedOpenTypeBehind(tag: PsiElement): Boolean {
        val typeNotation = typeNotationOf(tag) ?: return false
        if (tagsOf(typeNotation).lastOrNull() != tag) return false
        return isOpenTypeWithoutFurtherTags(typeNotation)
    }

    private fun isOpenTypeWithoutFurtherTags(typeNotation: PsiElement): Boolean {
        val resolved = AsnTypeResolver.resolve(typeNotation)
        return resolved.status == AsnTypeStatus.RESOLVED &&
                AsnObjectClassFieldSupport.isOpenType(resolved.target) &&
                resolved.chain.drop(1).all { tagsOf(it).isEmpty() }
    }

    /**
     * The mode [tag] actually has: the written one, otherwise the implied one ([impliedModeOf]).
     */
    fun effectiveModeOf(tag: PsiElement): AsnTagMode = writtenModeOf(tag) ?: impliedModeOf(tag)

    /**
     * Whether the `IMPLICIT`/`EXPLICIT` written behind [tag] is the mode it would have anyway, so it can be removed
     * without changing the meaning. `IMPLICIT` in front of an untagged `CHOICE` is never redundant, it is an error.
     */
    fun isModeRedundant(tag: PsiElement): Boolean {
        val written = writtenModeOf(tag) ?: return false
        return written == impliedModeOf(tag)
    }

    /**
     * Whether [tag] is `IMPLICIT` in front of an untagged `CHOICE`, which X.680 (07/2002) clause 30.8 forbids.
     */
    fun isImplicitOnUntaggedChoice(tag: PsiElement): Boolean =
        writtenModeOf(tag) == AsnTagMode.IMPLICIT && isUntaggedChoiceBehind(tag)

    // ---------------------------------------------------------------------------------------------------------
    // Tag default of the module
    // ---------------------------------------------------------------------------------------------------------

    /**
     * The `moduleDefinition` [element] is written in, `null` outside of a module.
     */
    fun moduleOf(element: PsiElement): PsiElement? =
        PsiTreeUtil.findFirstParent(element, false) { it.node?.elementType == AsnTypes.MODULE_DEFINITION }

    /**
     * The `tagDefault` of [module], `null` if it has none.
     */
    fun tagDefaultElementOf(module: PsiElement): PsiElement? =
        module.node?.findChildByType(AsnTypes.TAG_DEFAULT)?.psi

    /**
     * The tag default written in [tagDefault], `null` if its keyword is missing.
     */
    fun tagDefaultOfElement(tagDefault: PsiElement): AsnTagDefault? =
        tagDefault.node?.getChildren(null)?.firstNotNullOfOrNull { DEFAULT_TOKENS[it.elementType] }

    /**
     * The tag default written in the header of the module [element] is written in, `null` if there is none.
     */
    fun writtenTagDefaultOf(element: PsiElement): AsnTagDefault? =
        moduleOf(element)?.let(::tagDefaultElementOf)?.let(::tagDefaultOfElement)

    /**
     * The tag default that applies to [element]: the written one, `EXPLICIT TAGS` without one (X.680 (07/2002)
     * clause 12.2).
     */
    fun effectiveTagDefaultOf(element: PsiElement): AsnTagDefault =
        AsnTagDefault.effective(writtenTagDefaultOf(element))

    /**
     * The token of the header of [module] the tag default follows: the encoding reference default if written,
     * otherwise `DEFINITIONS`. `null` if neither is there.
     */
    fun tagDefaultAnchorOf(module: PsiElement): PsiElement? =
        module.node?.findChildByType(AsnTypes.ENCODING_REFERENCE_DEFAULT)?.psi
            ?: module.node?.findChildByType(AsnTypes.DEFINITIONS)?.psi

    // ---------------------------------------------------------------------------------------------------------
    // Tags of types and component lists
    // ---------------------------------------------------------------------------------------------------------

    /**
     * The mode of the tag automatic tagging gives a component of the type [typeNotation] (X.680 (07/2002) clauses
     * 24.7 and 28.4 via 30.6): `EXPLICIT` in front of an untagged `CHOICE` or open type, `IMPLICIT` otherwise.
     */
    fun automaticModeOf(typeNotation: PsiElement): AsnTagMode =
        if (isChoiceWithoutFurtherTags(typeNotation) || isOpenTypeWithoutFurtherTags(typeNotation)) {
            AsnTagMode.EXPLICIT
        } else {
            AsnTagMode.IMPLICIT
        }

    /**
     * The tags automatic tagging gives the components of [componentTypeList], one per component with a type, numbered
     * by the position of the component. Empty if automatic tagging is not applied ([isAutomaticallyTagged]).
     */
    fun automaticTagsOf(componentTypeList: PsiElement): List<AsnAutomaticTag> {
        if (!isAutomaticallyTagged(componentTypeList)) return emptyList()
        return AsnComponentTypeSupport.componentTypesOf(componentTypeList).mapIndexedNotNull { index, component ->
            typeNotationOfComponent(component)?.let { AsnAutomaticTag(index, it, automaticModeOf(it)) }
        }
    }

    /**
     * Whether automatic tagging is applied to [componentTypeList] (X.680 (07/2002) clauses 24.2 and 28.2): the module
     * has `AUTOMATIC TAGS` and none of the components is a tagged type.
     */
    fun isAutomaticallyTagged(componentTypeList: PsiElement): Boolean {
        if (effectiveTagDefaultOf(componentTypeList) != AsnTagDefault.AUTOMATIC) return false
        return AsnComponentTypeSupport.componentTypesOf(componentTypeList).none { component ->
            typeNotationOfComponent(component)?.let(::isTagged) ?: false
        }
    }

    /**
     * The `typeNotation` of [componentType], `null` if it is missing.
     */
    fun typeNotationOfComponent(componentType: PsiElement): PsiElement? =
        componentType.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi

    /**
     * The tags of every component of [componentTypeList], in order: the automatically assigned ones if automatic
     * tagging is applied, otherwise the ones of each component's type ([tagsOfType]). An entry is `null` if the tags
     * of that component cannot be determined.
     */
    fun componentTagsOf(componentTypeList: PsiElement): List<Set<AsnTagValue>?> {
        val components = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
        if (isAutomaticallyTagged(componentTypeList)) {
            return components.indices.map { setOf(AsnTagValue.contextSpecific(it)) }
        }
        return components.map { component -> typeNotationOfComponent(component)?.let(::tagsOfType) }
    }

    /**
     * The tags a value of [typeNotation] may be encoded with: the outermost tag if the type is tagged, the universal
     * tag of a builtin type, and the tags of all alternatives of an untagged `CHOICE` (X.680 (07/2002) clause 28.3).
     * `null` if they cannot be determined, e.g. for a type reference that cannot be resolved or a tag whose number is
     * unknown.
     */
    fun tagsOfType(typeNotation: PsiElement): Set<AsnTagValue>? = tagsOfType(typeNotation, mutableSetOf())

    private fun tagsOfType(typeNotation: PsiElement, visited: MutableSet<PsiElement>): Set<AsnTagValue>? {
        if (!visited.add(typeNotation)) return null
        // A type that names a type assignment has the tags of the type behind it, the outermost one first.
        val resolved = AsnTypeResolver.resolve(typeNotation)
        if (resolved.status != AsnTypeStatus.RESOLVED) return null
        resolved.chain.firstNotNullOfOrNull { tagsOf(it).firstOrNull() }
            ?.let { outermost -> return valueOf(outermost)?.let { setOf(it) } }
        val terminal = resolved.target
        val builtinType = AsnConstraintSupport.builtinTypeOf(terminal) ?: return null
        if (builtinType != AsnBuiltinType.CHOICE) return AsnTagValue.universalOf(builtinType)?.let { setOf(it) }
        val alternatives = terminal.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return null
        if (isAutomaticallyTagged(alternatives)) {
            return AsnComponentTypeSupport.componentTypesOf(alternatives).indices
                .map { AsnTagValue.contextSpecific(it) }.toSet()
        }
        val result = LinkedHashSet<AsnTagValue>()
        for (alternative in AsnComponentTypeSupport.componentTypesOf(alternatives)) {
            val type = typeNotationOfComponent(alternative) ?: return null
            result += tagsOfType(type, visited) ?: return null
        }
        return result
    }
}
