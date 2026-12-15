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
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Resolves a `definedType` (X.680 clause 16.1, e.g. the "Color" in "x Color ::= red") to the `typeAssignment` of the
 * same name declared in the same module, wherever in the module it stands. Works on incomplete trees: a missing or
 * non matching type assignment simply resolves to `null` instead of failing.
 */
class AsnDefinedTypeReference(element: PsiElement) :
    PsiReferenceBase<PsiElement>(element, element.textRange.shiftLeft(element.textRange.startOffset)) {
    override fun resolve(): PsiElement? = AsnTypeAssignmentSupport.targetOf(element)

    /**
     * No variants: the names of the type assignments are offered by the `AsnCompletionContributor` at every
     * position where a type may stand, also where the tree around the caret is broken and no `definedType` exists.
     * Offering them here too would list every name twice.
     */
    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val name = element.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.psi as? LeafPsiElement
            ?: throw IncorrectOperationException("definedType has no UPPER_REFERENCE leaf")
        name.replaceWithText(newElementName)
        return element
    }
}
