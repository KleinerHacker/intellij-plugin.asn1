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
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.util.IncorrectOperationException
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumerationSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves an `enumeratedValueRef`, a value written as a bare name. If the value's own type is `ENUMERATED`, the
 * name is first looked up in its enumeration item list (`x ENUMERATED { yes, no } ::= no`). Otherwise, or if there
 * is no such item, the name is a value reference (X.680 clause 14, e.g. `DEFAULT maxAge`) to a value assignment of
 * the same module, or to an information object assignment (X.681 clause 11); an assignment never resolves to itself. The grammar cannot tell both apart. Works on
 * incomplete trees: anything missing simply resolves to `null` instead of failing.
 */
class AsnEnumeratedValueReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? = resolveEnumerationItem() ?: resolveValueAssignment()

    private fun resolveEnumerationItem(): PsiElement? {
        val enumerationItemList = AsnEnumerationSupport.ownerEnumerationItemList(element) ?: return null
        return AsnEnumerationSupport.enumerationItemByName(enumerationItemList, element.text)
    }

    private fun resolveValueAssignment(): PsiElement? {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(element) ?: return null
        return (AsnDefinedValueSupport.valueAssignmentByName(moduleBody, element.text)
            ?: AsnObjectSupport.objectAssignmentByName(moduleBody, element.text))
            ?.takeUnless { PsiTreeUtil.isAncestor(it, element, false) }
    }

    override fun getVariants(): Array<Any> {
        val enumerationItemList = AsnEnumerationSupport.ownerEnumerationItemList(element) ?: return emptyArray()
        return AsnEnumerationSupport.enumerationItemsOf(enumerationItemList)
            .mapNotNull { AsnEnumerationSupport.nameOf(it) }
            .toTypedArray()
    }

    /**
     * Whether the value this reference is written as belongs to an `ENUMERATED` type, as opposed to some other type,
     * for which the name can only be a value reference.
     */
    fun isOwnerEnumerated(): Boolean = AsnEnumerationSupport.isOwnerEnumerated(element)

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("enumeratedValueRef has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
