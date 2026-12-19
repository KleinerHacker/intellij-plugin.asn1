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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `definedClass` (the `OPERATION` of `read OPERATION ::= { ... }`, X.681 clause 11) to the
 * `classAssignment` of the same name declared in the same module. Works on incomplete trees: a missing or non matching
 * class simply resolves to `null` instead of failing.
 *
 * The names of the classes are offered by the
 * [org.pcsoft.intellij.plugin.asn1.language.feature.completion.AsnCompletionContributor] at every position where a type
 * or class may stand, so [getVariants] offers nothing on its own.
 */
class AsnDefinedClassReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? = AsnObjectSupport.classOfDefinedClass(element)

    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val name = element.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("definedClass has no UPPER_REFERENCE leaf")
        name.replaceWithText(newElementName)
        return element
    }
}
