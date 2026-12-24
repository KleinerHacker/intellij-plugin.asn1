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
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnEnumeratedValueReference
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValue
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValueCategory
import java.math.BigDecimal

/**
 * Reads the value a value notation denotes, following value references. Answers `null` for everything that cannot be
 * determined: incomplete text, a value not matching its type, an unresolved or cyclic reference.
 */
object AsnValueEvaluator {
    /** The value of [valueNotation], which is a value of the type described by [governor]. */
    fun evaluate(valueNotation: PsiElement, governor: AsnGovernor): AsnValue? =
        evaluate(valueNotation, governor, mutableSetOf())

    private fun evaluate(valueNotation: PsiElement, governor: AsnGovernor, visited: MutableSet<PsiElement>): AsnValue? {
        ProgressManager.checkCanceled()
        if (PsiTreeUtil.hasErrorElements(valueNotation)) return null
        val value = valueNotation.firstChild ?: return null
        val type = governor.builtinType
        val category = type?.valueCategory
        return when (value.node?.elementType) {
            AsnTypes.NUMBER_VALUE -> number(value)?.takeIf { category == null || category == AsnValueCategory.NUMBER }
            AsnTypes.STRING_VALUE -> text(value)
                .takeIf { category == null || category == AsnValueCategory.STRING }

            AsnTypes.BOOLEAN_VALUE -> AsnValue.Bool(value.node?.findChildByType(AsnTypes.TRUE) != null)
                .takeIf { category == AsnValueCategory.BOOLEAN }

            AsnTypes.NULL_VALUE -> AsnValue.Null.takeIf { category == AsnValueCategory.NULL }
            AsnTypes.BINARY_VALUE -> bits(value)
                ?.takeIf { category == AsnValueCategory.BINARY || category == AsnValueCategory.BIT_STRING }

            AsnTypes.OBJECT_IDENTIFIER_VALUE -> arcs(value, visited)
            AsnTypes.NAMED_BIT_VALUE_LIST ->
                AsnValue.NamedBits(value.children.map { it.text }.toSet())
                    .takeIf { category == AsnValueCategory.BIT_STRING }

            AsnTypes.NAMED_VALUE_LIST -> record(value, governor, visited)
            AsnTypes.VALUE_LIST -> items(value, governor, visited)
            AsnTypes.CHOICE_VALUE -> chosen(value, governor, visited)
            AsnTypes.ENUMERATED_VALUE_REF -> reference(value, governor, visited)
            else -> null
        }
    }

    private fun number(numberValue: PsiElement): AsnValue.Numeric? {
        val node = numberValue.node ?: return null
        if (node.findChildByType(AsnTypes.PLUS_INFINITY) != null) return AsnValue.Numeric(1, BigDecimal.ZERO)
        if (node.findChildByType(AsnTypes.MINUS_INFINITY) != null) return AsnValue.Numeric(-1, BigDecimal.ZERO)
        if (node.findChildByType(AsnTypes.NOT_A_NUMBER) != null) return AsnValue.Numeric(2, BigDecimal.ZERO)
        val digits = (node.findChildByType(AsnTypes.NUMBER) ?: node.findChildByType(AsnTypes.REAL_NUMBER))?.text
        val number = digits?.toBigDecimalOrNull() ?: return null
        val negative = node.findChildByType(AsnTypes.MINUS) != null
        return AsnValue.Numeric.of(if (negative) number.negate() else number)
    }

    /**
     * The characters of a `cstring`: a doubled quote stands for one, and a line break together with the spacing
     * around it is no part of the string (X.680 clause 12.14).
     */
    private fun text(stringValue: PsiElement): AsnValue.Text {
        val content = StringBuilder()
        var child = stringValue.firstChild
        while (child != null) {
            when (child.node?.elementType) {
                AsnTypes.STRING_TEXT -> content.append(child.text)
                AsnTypes.STRING_ESCAPE -> content.append('"')
            }
            child = child.nextSibling
        }
        return AsnValue.Text(AsnStringSupport.joined(content.toString()))
    }

    private fun bits(binaryValue: PsiElement): AsnValue.Bits? {
        val end = binaryValue.node?.findChildByType(AsnTypes.BINARY_END)?.text ?: return null
        val content = binaryValue.node.findChildByType(AsnTypes.BINARY_TEXT)?.text.orEmpty()
            .filterNot { it.isWhitespace() }
        return when {
            end.endsWith("B") -> AsnValue.Bits(content).takeIf { content.all { it == '0' || it == '1' } }
            end.endsWith("H") -> {
                val digits = content.map { it.digitToIntOrNull(16) ?: return null }
                AsnValue.Bits(digits.joinToString("") { it.toString(2).padStart(4, '0') })
            }

            else -> null
        }
    }

    private fun arcs(value: PsiElement, visited: MutableSet<PsiElement>): AsnValue.Arcs? {
        val numbers = value.children.map { component ->
            val numberForm = PsiTreeUtil.collectElements(component) { it.node?.elementType == AsnTypes.NUMBER_FORM }
                .firstOrNull() ?: return null
            // A sign or a fraction is no arc (reported by the annotator), the arcs cannot be read then.
            if (numberForm.node?.findChildByType(AsnTypes.MINUS) != null ||
                numberForm.node?.findChildByType(AsnTypes.REAL_NUMBER) != null
            ) {
                return null
            }
            numberForm.node?.findChildByType(AsnTypes.NUMBER)?.text ?: run {
                val definedValue = numberForm.node?.findChildByType(AsnTypes.DEFINED_VALUE)?.psi ?: return null
                val target = AsnDefinedValueReference(definedValue).resolve() ?: return null
                val number = assigned(target, visited) as? AsnValue.Numeric ?: return null
                number.value.toPlainString()
            }
        }
        return AsnValue.Arcs(numbers)
    }

    private fun record(list: PsiElement, governor: AsnGovernor, visited: MutableSet<PsiElement>): AsnValue? {
        if (governor.builtinType == AsnBuiltinType.BIT_STRING) {
            return AsnValue.NamedBits(emptySet()).takeIf { list.children.isEmpty() }
        }
        if (governor.builtinType != AsnBuiltinType.SEQUENCE && governor.builtinType != AsnBuiltinType.SET) return null
        val componentTypeList =
            governor.typeNotation?.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return null
        val components = mutableMapOf<String, AsnValue?>()
        for (namedValue in AsnComponentTypeSupport.namedValuesOf(list)) {
            val name = namedValue.node?.findChildByType(AsnTypes.NAMED_VALUE_REF)?.text ?: return null
            val type = AsnComponentTypeSupport.componentTypeByName(componentTypeList, name)
                ?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
            val value = namedValue.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
            components[name] = if (type == null || value == null) {
                null
            } else {
                evaluate(value, AsnConstraintSupport.governorOfType(type), visited)
            }
        }
        return AsnValue.Record(components)
    }

    private fun items(list: PsiElement, governor: AsnGovernor, visited: MutableSet<PsiElement>): AsnValue? {
        if (governor.builtinType?.isCollection != true) return null
        val elementType = governor.typeNotation?.let(AsnCollectionTypeSupport::elementTypeNotationOf) ?: return null
        val elementGovernor = AsnConstraintSupport.governorOfType(elementType)
        val elements = list.children.mapNotNull { child ->
            when (child.node?.elementType) {
                AsnTypes.VALUE_NOTATION -> child
                AsnTypes.NAMED_VALUE -> child.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
                else -> null
            }
        }
        return AsnValue.Items(elements.map { evaluate(it, elementGovernor, visited) })
    }

    private fun chosen(value: PsiElement, governor: AsnGovernor, visited: MutableSet<PsiElement>): AsnValue? {
        if (governor.builtinType != AsnBuiltinType.CHOICE) return null
        val componentTypeList =
            governor.typeNotation?.node?.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi ?: return null
        val name = value.node?.findChildByType(AsnTypes.CHOICE_VALUE_REF)?.text ?: return null
        val type = AsnComponentTypeSupport.componentTypeByName(componentTypeList, name)
            ?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
        val inner = value.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi
        return AsnValue.Chosen(name, inner?.let { evaluate(it, AsnConstraintSupport.governorOfType(type), visited) })
    }

    private fun reference(ref: PsiElement, governor: AsnGovernor, visited: MutableSet<PsiElement>): AsnValue? {
        val target = AsnEnumeratedValueReference(ref).resolve() ?: return null
        if (target.node?.elementType == AsnTypes.ENUMERATION_ITEM) return AsnValue.Item(ref.text)
        val actual = target.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
            ?.let(AsnConstraintSupport::builtinTypeOf)
        val expected = governor.builtinType
        if (expected != null && actual != null && !expected.isAssignableFrom(actual)) return null
        return assigned(target, visited)
    }

    /** The value of the value assignment [valueAssignment], `null` if it is part of a cycle of references. */
    private fun assigned(valueAssignment: PsiElement, visited: MutableSet<PsiElement>): AsnValue? {
        if (!visited.add(valueAssignment)) return null
        try {
            val type = valueAssignment.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
            val value = valueAssignment.node?.findChildByType(AsnTypes.VALUE_NOTATION)?.psi ?: return null
            return evaluate(value, AsnConstraintSupport.governorOfType(type), visited)
        } finally {
            visited.remove(valueAssignment)
        }
    }
}
