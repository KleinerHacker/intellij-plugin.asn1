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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnConstraintResult
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValueCategory
import java.math.BigDecimal

/**
 * Generates a syntactically valid placeholder value notation text for a `typeNotation`, used by
 * `AsnAddMissingMandatoryComponentsFix` to fill in a missing mandatory `SEQUENCE`/`SET` component. Recurses into
 * a nested `SEQUENCE`/`SET`/`CHOICE` so its own mandatory components are filled in too. Works on incomplete
 * trees: a type for which no valid placeholder can be formed (e.g. an `ENUMERATED` with no declared item)
 * answers `null` instead of producing invalid text.
 */
object AsnDefaultValueSupport {
    /**
     * A placeholder value notation text for [typeNotation], or `null` if none can be formed.
     */
    fun placeholderValueTextFor(typeNotation: PsiElement): String? {
        val placeholder = unconstrainedPlaceholderFor(AsnTypeResolver.effective(typeNotation)) ?: return null
        return constrainedPlaceholderFor(typeNotation) ?: placeholder
    }

    /**
     * A value written in a constraint of [typeNotation] that satisfies all of them, if the usual placeholder of a
     * simple type might not; `null` if the usual one is to be used.
     */
    private fun constrainedPlaceholderFor(typeNotation: PsiElement): String? {
        val constraints = AsnTypeResolver.constraintsAlongChain(typeNotation)
        if (constraints.isEmpty()) return null
        val governor = AsnConstraintSupport.governorOfType(typeNotation)
        fun permitted(value: AsnValue) = constraints.none {
            AsnConstraintEvaluator.evaluate(value, it, governor) == AsnConstraintResult.VIOLATED
        }
        val usual = when (governor.builtinType?.valueCategory) {
            AsnValueCategory.NUMBER -> AsnValue.Numeric.of(BigDecimal.ZERO)
            AsnValueCategory.STRING -> AsnValue.Text("")
            AsnValueCategory.BOOLEAN -> AsnValue.Bool(false)
            else -> return null
        }
        if (permitted(usual)) return null
        return constraints.asSequence()
            .flatMap { constraint ->
                PsiTreeUtil.collectElements(constraint) { it.node?.elementType == AsnTypes.VALUE_NOTATION }.asSequence()
            }
            .firstOrNull { notation ->
                val value = AsnValueEvaluator.evaluate(notation, governor)
                value != null && value::class == usual::class && permitted(value)
            }
            ?.text
    }

    private fun unconstrainedPlaceholderFor(typeNotation: PsiElement): String? {
        val builtinType = AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) ?: return "{ }"
        return when (builtinType) {
            AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET -> sequenceOrSetPlaceholderFor(typeNotation)
            AsnBuiltinType.CHOICE -> choicePlaceholderFor(typeNotation)
            AsnBuiltinType.ENUMERATED -> enumeratedPlaceholderFor(typeNotation)
            else -> when (builtinType.valueCategory) {
                AsnValueCategory.NUMBER -> "0"
                AsnValueCategory.STRING -> "\"\""
                AsnValueCategory.BOOLEAN -> "FALSE"
                AsnValueCategory.NULL -> "NULL"
                AsnValueCategory.BINARY -> "''H"
                AsnValueCategory.BIT_STRING -> "{ }"
                AsnValueCategory.OBJECT_IDENTIFIER -> "{ 0 }"
                else -> "{ }"
            }
        }
    }

    /**
     * A `{ name value, ... }` text giving every mandatory component of [typeNotation]'s own `componentTypeList`
     * a placeholder value, or `{ }` if it has none or no mandatory ones.
     */
    private fun sequenceOrSetPlaceholderFor(typeNotation: PsiElement): String {
        val componentTypeList = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return "{ }"
        val entries = AsnComponentTypeSupport.componentTypesOf(componentTypeList)
            .filter { AsnComponentTypeSupport.isMandatory(it) }
            .mapNotNull(::namedValueTextFor)
        return if (entries.isEmpty()) "{ }" else "{ ${entries.joinToString(", ")} }"
    }

    /**
     * A `name value` text for the mandatory [componentType], or `null` if its name, type or own placeholder
     * value cannot be determined.
     */
    private fun namedValueTextFor(componentType: PsiElement): String? {
        val name = AsnComponentTypeSupport.nameOf(componentType) ?: return null
        val typeNotation = componentType.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
        val value = placeholderValueTextFor(typeNotation) ?: return null
        return "$name $value"
    }

    /**
     * A `name: value` text choosing [typeNotation]'s first declared alternative, or `null` if it has none, or
     * that alternative's own name, type or placeholder value cannot be determined.
     */
    private fun choicePlaceholderFor(typeNotation: PsiElement): String? {
        val componentTypeList = typeNotation.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return null
        val first = AsnComponentTypeSupport.componentTypesOf(componentTypeList).firstOrNull() ?: return null
        val name = AsnComponentTypeSupport.nameOf(first) ?: return null
        val innerTypeNotation = first.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
        val innerValue = placeholderValueTextFor(innerTypeNotation) ?: return null
        return "$name: $innerValue"
    }

    /**
     * The name of [typeNotation]'s first declared enumeration item, or `null` if it has none.
     */
    private fun enumeratedPlaceholderFor(typeNotation: PsiElement): String? {
        val enumerationItemList = typeNotation.node?.findChildByType(AsnTypes.ENUMERATION_ITEM_LIST)?.psi ?: return null
        val first = AsnEnumerationSupport.enumerationItemsOf(enumerationItemList).firstOrNull() ?: return null
        return AsnEnumerationSupport.nameOf(first)
    }
}
