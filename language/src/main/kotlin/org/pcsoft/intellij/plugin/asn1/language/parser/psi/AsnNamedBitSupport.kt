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

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * Null-safe PSI queries around named bits (X.680 clause 22.1/22.4, `BIT STRING { urgent(0), active(1) }`). Works
 * on incomplete trees: every query answers `null` or an empty list instead of failing when the expected structure
 * is not there.
 */
object AsnNamedBitSupport {
    /**
     * The `typeNotation` of the `valueAssignment` that [element] is written in, or `null` if [element] is not
     * inside a value assignment.
     */
    fun ownerTypeNotation(element: PsiElement): PsiElement? {
        var current: PsiElement? = element
        while (current != null && current.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) {
            current = current.parent
        }
        return current?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi
    }

    /**
     * The `namedBitList` of the `typeNotation` of the `valueAssignment` that [element] is written in, or `null` if
     * [element] is not inside a value assignment or that assignment's type has no named bit list.
     */
    fun ownerNamedBitList(element: PsiElement): PsiElement? =
        ownerTypeNotation(element)?.node?.findChildByType(AsnTypes.NAMED_BIT_LIST)?.psi

    /**
     * Whether the `typeNotation` of the `valueAssignment` that [element] is written in is written as the builtin
     * type `BIT STRING`, regardless of whether it actually declares a named bit list.
     */
    fun isOwnerBitString(element: PsiElement): Boolean {
        val typeNotation = ownerTypeNotation(element) ?: return false
        return AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) == AsnBuiltinType.BIT_STRING
    }

    /**
     * Every `namedBit` declared directly inside [namedBitList], in order.
     */
    fun namedBitsOf(namedBitList: PsiElement): List<PsiElement> =
        namedBitList.children.filter { it.node?.elementType == AsnTypes.NAMED_BIT }

    /**
     * The declared name of [namedBit] (its leading `IDENTIFIER`), or `null` if it is missing (incomplete input).
     */
    fun nameOf(namedBit: PsiElement): String? =
        namedBit.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * The `namedBit` declared inside [namedBitList] whose name equals [name], or `null` if there is none.
     */
    fun namedBitByName(namedBitList: PsiElement, name: String): PsiElement? =
        namedBitsOf(namedBitList).firstOrNull { nameOf(it) == name }

    /**
     * The `namedBitList` of the `typeNotation` of the value assignment whose value's braces [position] lies in,
     * found by a leaf level backward scan instead of the PSI structure of the braces themselves: at completion
     * time the completion system's dummy identifier may lex differently than real input (e.g. as `UPPER_REFERENCE`
     * instead of `IDENTIFIER`), which can make the real parser choose a different, tolerant alternative for the
     * enclosing braces. Returns `null` if [position] is not directly inside an open pair of braces, that pair is
     * not the value of a value assignment (its own previous token is not `::=`), or that assignment's type is not
     * `BIT STRING`.
     */
    fun namedBitListForValuePosition(position: PsiElement): PsiElement? {
        var leaf: PsiElement? = PsiTreeUtil.prevLeaf(position, true)
        while (leaf != null) {
            val type = leaf.node?.elementType
            if (type == AsnTypes.RBRACE) return null
            if (type == AsnTypes.LBRACE) break
            leaf = PsiTreeUtil.prevLeaf(leaf, true)
        }
        val openBrace = leaf ?: return null

        var before: PsiElement? = PsiTreeUtil.prevLeaf(openBrace, true)
        while (before != null && (before is PsiWhiteSpace || before is PsiComment)) {
            before = PsiTreeUtil.prevLeaf(before, true)
        }
        if (before?.node?.elementType != AsnTypes.ASSIGN) return null

        var valueAssignment: PsiElement? = before
        while (valueAssignment != null && valueAssignment.node?.elementType != AsnTypes.VALUE_ASSIGNMENT) {
            valueAssignment = valueAssignment.parent
        }
        val typeNotation = valueAssignment?.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return null
        if (AsnBuiltinType.ofPhrase(AsnBuiltinType.phraseOf(typeNotation)) != AsnBuiltinType.BIT_STRING) return null
        return typeNotation.node?.findChildByType(AsnTypes.NAMED_BIT_LIST)?.psi
    }
}
