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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.util.IncorrectOperationException
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `namedBitValueRef` (`{ urgent, active }`) to the `namedBit` of the same name declared in the named
 * bit list of the value's own type notation. Works on incomplete trees: a missing or non matching named bit list
 * simply resolves to `null` instead of failing.
 */
class AsnNamedBitValueReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? {
        val namedBitList = AsnNamedBitSupport.ownerNamedBitList(element) ?: return null
        return AsnNamedBitSupport.namedBitByName(namedBitList, element.text)
    }

    override fun getVariants(): Array<Any> {
        val namedBitList = AsnNamedBitSupport.ownerNamedBitList(element) ?: return emptyArray()
        return AsnNamedBitSupport.namedBitsOf(namedBitList)
            .mapNotNull { AsnNamedBitSupport.nameOf(it) }
            .toTypedArray()
    }

    /**
     * Whether the named bit list this reference points into actually belongs to a `BIT STRING` type, as opposed
     * to some other, unrelated type that merely happens to declare the same bracket structure.
     */
    fun isOwnerBitString(): Boolean = AsnNamedBitSupport.isOwnerBitString(element)

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("namedBitValueRef has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
