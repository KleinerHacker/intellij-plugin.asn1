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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport

/**
 * Resolves a literal word of the body of an object (the `CODE` of `{ CODE 1 }`, X.681 clause 11.5) to the `classField`
 * the `WITH SYNTAX` list of the class introduces with that word. The word is no name of the field, so renaming the
 * field leaves the word as it is. Works on incomplete trees: a word that is no literal of the class, or an unknown
 * class, simply resolves to `null` instead of failing; the reference is soft, since a word may as well be a word of
 * a type.
 */
class AsnObjectWordReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset), true) {
    override fun resolve(): PsiElement? {
        val objectAssignment = AsnObjectSupport.ownerObjectOf(element) ?: return null
        return AsnObjectSupport.layoutOf(objectAssignment).entries.firstOrNull { it.name == element }?.field
    }

    override fun getVariants(): Array<Any> = emptyArray()

    /**
     * The word is spelled by the `WITH SYNTAX` list and not named after the field, so a rename of the field does not
     * touch it.
     */
    override fun handleElementRename(newElementName: String): PsiElement = element
}
