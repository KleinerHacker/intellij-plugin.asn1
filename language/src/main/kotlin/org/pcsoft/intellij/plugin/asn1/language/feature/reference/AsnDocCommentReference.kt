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
import com.intellij.psi.ElementManipulators
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReferenceBase
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentTargetSupport
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocCommentTag
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * The name behind a `@ref`, `@see`, `@field` or `@param` tag of a documentation comment. Such a reference documents only,
 * it does not count as a use of its target.
 */
sealed class AsnDocCommentReference(
    comment: AsnBlockComment,
    private val tag: AsnDocCommentTag,
    range: TextRange,
) : PsiReferenceBase<AsnBlockComment>(comment, range) {
    /** No variants: the `AsnDocCommentCompletionContributor` offers the names. */
    override fun getVariants(): Array<Any> = emptyArray()

    /**
     * Writes [newElementName] at every tag of this comment which names the same in one step (`@field` and `@param` name
     * the same things, as do `@ref` and `@see`): the comment is one single leaf which is replaced as a whole, so the further references of the old
     * leaf have nothing left to do.
     */
    override fun handleElementRename(newElementName: String): PsiElement {
        val comment = element
        if (!comment.isValid) return comment
        var text = comment.text
        val tags = AsnDocCommentSupport.tagsOf(text)
        val sameKind = if (tag.tag?.describesMember == true) {
            tags.filter { it.tag?.describesMember == true }
        } else {
            tags.filter { it.tag == AsnDocTag.REF } + AsnDocCommentSupport.seeNamesOf(text)
        }
        sameKind.filter { it.value == tag.value }
            .mapNotNull { it.valueRange }
            .sortedBy { it.startOffset }
            .asReversed()
            .forEach { text = it.replace(text, newElementName) }
        return ElementManipulators.getNotNullManipulator(comment)
            .handleContentChange(comment, TextRange(0, comment.textLength), text) ?: comment
    }
}

/** `@ref Name` or `@see Name`: a type, value, class, object or object set of the module. */
class AsnDocRefReference(comment: AsnBlockComment, private val name: String, tag: AsnDocCommentTag, range: TextRange) :
    AsnDocCommentReference(comment, tag, range) {
    /** The assignment of that name in the module, or `null` if there is none. */
    override fun resolve(): PsiElement? =
        AsnDocCommentTargetSupport.definitionsOf(element).firstOrNull { it.first == name }?.second
}

/** `@field name` or `@param name`: a component, enumeration item, named bit or class field of the documented definition. */
class AsnDocFieldReference(comment: AsnBlockComment, private val name: String, tag: AsnDocCommentTag, range: TextRange) :
    AsnDocCommentReference(comment, tag, range) {
    /** The declaration of that name in the documented definition, or `null` if there is none. */
    override fun resolve(): PsiElement? =
        AsnDocCommentTargetSupport.fieldsOf(element).firstOrNull { it.first == name }?.second
}
