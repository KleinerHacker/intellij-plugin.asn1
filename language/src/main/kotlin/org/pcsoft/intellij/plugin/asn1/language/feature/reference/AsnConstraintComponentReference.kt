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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `constraintComponentRef` (`WITH COMPONENTS { ..., age (0..10) }`'s "age") to the `componentType` of the
 * same name of the constrained `SEQUENCE`, `SET` or `CHOICE` type. Works on incomplete trees: a missing declaration
 * simply resolves to `null`.
 */
class AsnConstraintComponentReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? = AsnConstraintSupport.componentOf(element)

    override fun getVariants(): Array<Any> =
        AsnConstraintSupport.componentTypeListOf(element)
            ?.let(AsnComponentTypeSupport::componentTypesOf)
            .orEmpty()
            .mapNotNull { AsnComponentTypeSupport.nameOf(it) }
            .toTypedArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val identifier = element.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("constraintComponentRef has no IDENTIFIER leaf")
        identifier.replaceWithText(newElementName)
        return element
    }
}
