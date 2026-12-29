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
import org.pcsoft.intellij.plugin.asn1.language.types.AsnValueCategory

/**
 * Whether a value notation has the form a builtin type requires ([AsnBuiltinType.valueCategory]).
 */
object AsnValueTypeSupport {
    private val REFERENCE_TYPES = setOf(
        AsnTypes.DEFINED_VALUE, AsnTypes.NAMED_BIT_VALUE_REF, AsnTypes.ENUMERATED_VALUE_REF, AsnTypes.NAMED_VALUE_REF,
        AsnTypes.CHOICE_VALUE_REF,
    )

    /**
     * Whether [valueNotation] is to be reported as not matching [type]. A type whose values are not checked never
     * mismatches, and neither does a value containing a reference of its own: such a reference gets a more precise
     * diagnostic of its own.
     */
    fun isMismatch(type: AsnBuiltinType, valueNotation: PsiElement): Boolean {
        val category = type.valueCategory ?: return false
        // Only an open type takes a value that names its type (X.681 clause 14.6), and that is no builtin type.
        if (valueNotation.node?.findChildByType(AsnTypes.OPEN_TYPE_VALUE) != null) return true
        if (matches(type, category, valueNotation)) return false
        return PsiTreeUtil.collectElements(valueNotation) { it.node?.elementType in REFERENCE_TYPES }.isEmpty()
    }

    private fun matches(type: AsnBuiltinType, category: AsnValueCategory, valueNotation: PsiElement): Boolean {
        fun child(elementType: com.intellij.psi.tree.IElementType) =
            valueNotation.node?.findChildByType(elementType)?.psi
        return when (category) {
            AsnValueCategory.NUMBER -> {
                val number = child(AsnTypes.NUMBER_VALUE) ?: return false
                // An INTEGER has neither a fraction nor one of the special real values.
                type != AsnBuiltinType.INTEGER || number.node?.findChildByType(AsnTypes.NUMBER) != null
            }

            // BIT STRING accepts its literal form ('101'B), the named bit list ({ urgent, active }) and the empty
            // form ({ }), which is parsed as an empty named value list.
            AsnValueCategory.BIT_STRING -> child(AsnTypes.BINARY_VALUE) != null ||
                    child(AsnTypes.NAMED_BIT_VALUE_LIST) != null ||
                    child(AsnTypes.NAMED_VALUE_LIST)?.let { AsnComponentTypeSupport.namedValuesOf(it).isEmpty() } == true

            AsnValueCategory.STRING -> child(AsnTypes.STRING_VALUE) != null
            AsnValueCategory.BOOLEAN -> child(AsnTypes.BOOLEAN_VALUE) != null
            AsnValueCategory.NULL -> child(AsnTypes.NULL_VALUE) != null
            AsnValueCategory.BINARY -> child(AsnTypes.BINARY_VALUE) != null
            AsnValueCategory.OBJECT_IDENTIFIER -> child(AsnTypes.OBJECT_IDENTIFIER_VALUE) != null
            AsnValueCategory.ENUMERATED -> child(AsnTypes.ENUMERATED_VALUE_REF) != null
            AsnValueCategory.NAMED_VALUE_LIST -> child(AsnTypes.NAMED_VALUE_LIST) != null
            AsnValueCategory.CHOICE -> child(AsnTypes.CHOICE_VALUE) != null
            AsnValueCategory.VALUE_LIST -> child(AsnTypes.VALUE_LIST) != null
        }
    }
}
