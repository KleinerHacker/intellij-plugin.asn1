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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport

/**
 * Resolves an `objectSetElementRef` (the `read` and the `Other` of `Operations OPERATION ::= { read | Other }`, X.681
 * clause 12) to the `objectAssignment` or the `objectSetAssignment` of the same name declared in the same module. Works
 * on incomplete trees: a name that nothing declares simply resolves to `null` instead of failing; the annotator reports
 * it.
 *
 * The names are offered by the [org.pcsoft.intellij.plugin.asn1.language.feature.completion.AsnCompletionContributor]
 * inside the body of a set, so [getVariants] offers nothing on its own.
 */
class AsnObjectSetElementReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? = AsnObjectSetSupport.resolveElement(element)

    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val name = element.firstChild as? LeafPsiElement
            ?: throw IncorrectOperationException("objectSetElementRef has no leaf")
        name.replaceWithText(newElementName)
        return element
    }
}
