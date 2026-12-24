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
 * Base class of the generated `classField` PSI element ([AsnClassFieldNameOwner]): the declaration's name is the word
 * behind the optional ampersand, without the ampersand. The ampersand stays in place when the field is renamed, a
 * field written without one keeps being written that way (the annotator reports it).
 */
abstract class AsnClassFieldMixin(node: ASTNode) : ASTWrapperPsiElement(node), AsnClassFieldNameOwner {
    override fun getNameIdentifier(): PsiElement? = AsnClassSupport.nameElementOf(this)

    override fun getName(): String? = nameIdentifier?.text

    /**
     * The offset of the name, behind the ampersand: the platform finds the declaration under the caret (rename, find
     * usages, navigation) only if the text offset of the element is the start of its name identifier.
     */
    override fun getTextOffset(): Int = nameIdentifier?.textRange?.startOffset ?: super.getTextOffset()

    override fun setName(name: String): PsiElement {
        (nameIdentifier as? LeafPsiElement)?.replaceWithText(name.removePrefix("&"))
        return this
    }
}
