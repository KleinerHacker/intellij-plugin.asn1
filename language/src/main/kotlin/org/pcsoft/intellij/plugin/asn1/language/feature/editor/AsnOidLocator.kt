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

package org.pcsoft.intellij.plugin.asn1.language.feature.editor

import com.intellij.openapi.components.service
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjIdSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.services.AsnOidRegistryService

/**
 * An object identifier in the code that can be edited with the [AsnObjectIdentifierDialog].
 *
 * @property openBrace The `{` leaf in front of the arcs.
 * @property closeBrace The `}` leaf behind the arcs.
 * @property arcs The arcs written between the braces, none of them open.
 */
class AsnOidLocation(val openBrace: PsiElement, val closeBrace: PsiElement, val arcs: List<AsnOidArc>) {
    /**
     * The range between the braces, i.e. the text that is replaced when the object identifier is edited.
     */
    val innerRange: TextRange
        get() = TextRange(openBrace.textRange.endOffset, closeBrace.textRange.startOffset)
}

/**
 * Finds the object identifiers in the code: the identifier of a module header and the object identifier values.
 * A location is only given if the object identifier can be read completely and without any error, otherwise
 * nothing is found at all - the editor must never be offered for text it cannot read back.
 */
object AsnOidLocator {
    private val ARC_TOKENS = setOf(AsnTypes.IDENTIFIER, AsnTypes.NUMBER, AsnTypes.LPAREN, AsnTypes.RPAREN)

    /**
     * The object identifier whose opening brace is [leaf], `null` if [leaf] is no such brace or the object
     * identifier of it cannot be read without any error.
     */
    fun locate(leaf: PsiElement): AsnOidLocation? {
        if (!leaf.isValid || typeOf(leaf) != AsnTypes.LBRACE) return null
        val container = leaf.parent ?: return null
        val containerType = typeOf(container)
        if (containerType != AsnTypes.DEFINITIVE_IDENTIFIER && containerType != AsnTypes.OBJECT_IDENTIFIER_VALUE) return null
        if (containerType == AsnTypes.OBJECT_IDENTIFIER_VALUE && !AsnObjIdSupport.isDeclaredObjectIdentifierType(leaf)) return null
        if (hasErrorAround(container)) return null

        val leaves = ArrayList<PsiElement>()
        collectLeaves(container, leaves)
        val significant = leaves.filter { it !is PsiWhiteSpace }
        if (significant.size < 3 || significant.first() != leaf || typeOf(significant.last()) != AsnTypes.RBRACE) return null
        val inner = significant.subList(1, significant.size - 1)
        if (inner.any { it is PsiComment || typeOf(it) !in ARC_TOKENS }) return null

        val closeBrace = significant.last()
        val text = container.text
        val base = container.textRange.startOffset
        val innerText = text.substring(
            leaf.textRange.endOffset - base,
            (closeBrace.textRange.startOffset - base).coerceAtLeast(leaf.textRange.endOffset - base),
        )
        val arcs = AsnObjectIdentifierSupport.parse(innerText)
        if (arcs.isEmpty() || arcs.any { it.isOpen }) return null
        if (arcs.joinToString("") { it.text } != innerText.filterNot { it.isWhitespace() }) return null
        val registry = service<AsnOidRegistryService>().registry
        if (AsnObjectIdentifierSupport.errors(registry, arcs).any { it != null }) return null
        return AsnOidLocation(leaf, closeBrace, arcs)
    }

    private fun hasErrorAround(container: PsiElement): Boolean {
        if (PsiTreeUtil.hasErrorElements(container)) return true
        if (PsiTreeUtil.skipWhitespacesAndCommentsForward(container) is PsiErrorElement) return true
        var sibling = container.parent?.firstChild
        while (sibling != null) {
            if (sibling is PsiErrorElement) return true
            sibling = sibling.nextSibling
        }
        return false
    }

    private fun collectLeaves(element: PsiElement, into: MutableList<PsiElement>) {
        var child = element.firstChild
        if (child == null) {
            into.add(element)
            return
        }
        while (child != null) {
            collectLeaves(child, into)
            child = child.nextSibling
        }
    }

    private fun typeOf(element: PsiElement?): IElementType? = element?.node?.elementType
}
