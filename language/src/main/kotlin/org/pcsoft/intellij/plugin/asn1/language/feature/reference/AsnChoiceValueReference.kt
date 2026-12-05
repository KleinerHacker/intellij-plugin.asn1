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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `choiceValueRef` (`telephone: "0123456789"`'s "telephone") to the `componentType` of the same name
 * declared in the componentTypeList of the value's own (`CHOICE`) type notation (X.680 clause 29.6). Works on
 * incomplete trees: a missing or non matching componentTypeList simply resolves to `null` instead of failing.
 */
class AsnChoiceValueReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? {
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfChoiceValueRef(element) ?: return null
        return AsnComponentTypeSupport.componentTypeByName(componentTypeList, element.text)
    }

    override fun getVariants(): Array<Any> {
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfChoiceValueRef(element) ?: return emptyArray()
        return AsnComponentTypeSupport.componentTypesOf(componentTypeList)
            .mapNotNull { AsnComponentTypeSupport.nameOf(it) }
            .toTypedArray()
    }

    /**
     * Whether the componentTypeList this reference points into actually belongs to a `CHOICE` type, as opposed
     * to some other, unrelated type that merely happens to be referenced this way.
     */
    fun isOwnerChoice(): Boolean {
        val componentTypeList = AsnComponentTypeSupport.ownerComponentTypeListOfChoiceValueRef(element) ?: return false
        return AsnComponentTypeSupport.isOwnerChoice(componentTypeList)
    }

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("choiceValueRef has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
