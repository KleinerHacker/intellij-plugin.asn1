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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves an `objectFieldRef` (the `code` of `&code 1` in the raw notation of an object, X.681 clause 11.4) to the
 * `classField` of that name in the class of the object. The ampersand is not part of the reference, the class field is
 * renamed together with all its settings. Works on incomplete trees: an unknown class or field simply resolves to
 * `null` instead of failing.
 */
class AsnObjectFieldReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? {
        val classAssignment = AsnObjectSupport.ownerObjectOf(element)?.let(AsnObjectSupport::classOf) ?: return null
        return AsnClassSupport.fieldByName(classAssignment, element.text)
    }

    /**
     * No variants: the fields are offered by the `AsnCompletionContributor`, which also writes the ampersand.
     */
    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val name = element.firstChild as? LeafPsiElement
            ?: throw IncorrectOperationException("objectFieldRef has no name leaf")
        name.replaceWithText(newElementName.removePrefix("&"))
        return element
    }
}
