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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnCollectionTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `namedValueRef` (`{ name "Max", age 42 }`'s "name"/"age") to the `componentType` of the same name
 * declared in the componentTypeList of the value's own (SEQUENCE/SET) type notation (X.680 clauses 25.8/26.6). In a
 * `SEQUENCE OF`/`SET OF` value (`{ port 80 }`) it resolves to the `namedType` of the element instead. Works on
 * incomplete trees: a missing or non matching declaration simply resolves to `null` instead of failing.
 */
class AsnNamedValueReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    private val valueList: PsiElement?
        get() = element.parent?.parent?.takeIf { it.node?.elementType == AsnTypes.VALUE_LIST }

    override fun resolve(): PsiElement? {
        val list = valueList
        if (list != null) {
            return AsnCollectionTypeSupport.namedElementOfValueList(list)
                ?.takeIf { AsnComponentTypeSupport.nameOf(it) == element.text }
        }
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfNamedValueRef(element) ?: return null
        return AsnComponentTypeSupport.componentTypeByName(componentTypeList, element.text)
    }

    override fun getVariants(): Array<Any> {
        val list = valueList
        val declarations = if (list != null) {
            listOfNotNull(AsnCollectionTypeSupport.namedElementOfValueList(list))
        } else {
            AsnComponentTypeSupport.ownerComponentTypeListOfNamedValueRef(element)
                ?.let(AsnComponentTypeSupport::componentTypesOf)
                .orEmpty()
        }
        return declarations.mapNotNull { AsnComponentTypeSupport.nameOf(it) }.toTypedArray()
    }

    /**
     * Whether this name stands in front of an element of a `SEQUENCE OF`/`SET OF` value.
     */
    fun isListElement(): Boolean = valueList != null

    /**
     * Whether the componentTypeList this reference points into actually belongs to a `SEQUENCE`/`SET` type, as
     * opposed to some other, unrelated type that merely happens to be referenced this way.
     */
    fun isOwnerSequenceOrSet(): Boolean {
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfNamedValueRef(element) ?: return false
        return AsnComponentTypeSupport.isOwnerSequenceOrSet(componentTypeList)
    }

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("namedValueRef has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
