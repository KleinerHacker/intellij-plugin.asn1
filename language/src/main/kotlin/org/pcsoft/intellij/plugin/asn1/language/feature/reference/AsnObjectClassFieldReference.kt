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

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import com.intellij.psi.impl.source.tree.LeafPsiElement
import com.intellij.util.IncorrectOperationException
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldSupport

/**
 * Resolves an `objectClassFieldRef` (the `ArgumentType` of `OPERATION.&ArgumentType`, X.681 clause 14) to the
 * `classField` of that name in the class named in front of the ".". The ampersand is not part of the reference: it
 * is the same field whether it is written with or without it, the missing one is reported by the annotator. Works
 * on incomplete trees: an unknown class or field simply resolves to `null` instead of failing.
 *
 * The completion of the fields is done by the
 * [org.pcsoft.intellij.plugin.asn1.language.feature.completion.AsnCompletionContributor], which also inserts a
 * missing ampersand, so [getVariants] offers nothing on its own.
 */
class AsnObjectClassFieldReference(element: PsiElement) : PsiReferenceBase<PsiElement>(element, nameRangeOf(element)) {
    override fun resolve(): PsiElement? = AsnObjectClassFieldSupport.resolveFieldRef(element)

    override fun getVariants(): Array<Any> = emptyArray()

    override fun handleElementRename(newElementName: String): PsiElement {
        val name = AsnClassSupport.nameElementOfRef(element) as? LeafPsiElement
            ?: throw IncorrectOperationException("objectClassFieldRef has no name leaf")
        name.replaceWithText(newElementName.removePrefix("&"))
        return element
    }

    private companion object {
        /** The range of the name behind the ampersand, relative to [element]; empty if the name is missing. */
        fun nameRangeOf(element: PsiElement): TextRange {
            val name = AsnClassSupport.nameElementOfRef(element) ?: return TextRange.EMPTY_RANGE
            return TextRange.from(name.startOffsetInParent, name.textLength)
        }
    }
}
