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

package org.pcsoft.intellij.plugin.asn1.language.parser.psi

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.psi.PsiElement
import com.intellij.psi.impl.source.tree.LeafPsiElement

/**
 * Base class of the generated `typeAssignment` PSI element ([AsnTypeAssignmentNameOwner]): the declaration's name is
 * its leading `UPPER_REFERENCE` token (also if the name is spelled with a lowercase first letter, which the annotator
 * reports; the words of its type are wrapped in the `typeNotation`), renameable like any other named element.
 */
abstract class AsnTypeAssignmentMixin(node: ASTNode) : ASTWrapperPsiElement(node), AsnTypeAssignmentNameOwner {
    override fun getNameIdentifier(): PsiElement? = AsnTypeAssignmentSupport.nameElementOf(this)

    override fun getName(): String? = nameIdentifier?.text

    override fun setName(name: String): PsiElement {
        (nameIdentifier as? LeafPsiElement)?.replaceWithText(name)
        return this
    }
}
