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
}
