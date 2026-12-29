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

package org.pcsoft.intellij.plugin.asn1.language.feature.documentation

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentTargetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/** The longest head of a documentation which is shown completely. */
private const val MAX_HEAD_LENGTH = 120

/**
 * What the quick documentation needs from the tree: the comment of a declaration and the line it is shown with. Works on
 * incomplete trees: what is not there simply yields nothing.
 */
object AsnDocumentationSupport {
    private val BLANKS = Regex("""\s+""")

    /** Whether [element] is a declaration with a documentation: a module or what a comment may stand in front of. */
    fun isDocumentable(element: PsiElement): Boolean =
        isModule(element) || AsnDocCommentTargetSupport.isDocumentable(element)

    /** The module whose name [leaf] is, or `null`. */
    fun moduleNamedBy(leaf: PsiElement): PsiElement? {
        val identifier = leaf.parent?.takeIf {
            it.node?.elementType == AsnTypes.MODULE_IDENTIFIER && it.firstChild == leaf
        } ?: return null
        return identifier.parent?.takeIf(::isModule)
    }

    /**
     * The documentation comment of [element]: the last one in front of it, only whitespace and further comments may
     * stand between. `null` if there is none.
     */
    fun commentOf(element: PsiElement): PsiElement? {
        val comment = generateSequence(PsiTreeUtil.prevLeaf(element)) { PsiTreeUtil.prevLeaf(it) }
            .takeWhile { it is PsiComment || it is PsiWhiteSpace || it.textLength == 0 }
            .firstOrNull { it is PsiComment && AsnDocCommentSupport.isDocComment(it.text) }
            ?: return null
        if (isModule(element)) return comment
        return comment.takeIf { AsnDocCommentTargetSupport.documentedElementOf(it) == element }
    }

    /**
     * The comment of an enclosing definition which may describe [member] with `@field`, together with the name of the
     * member, or `null` if there is none.
     */
    fun describingCommentOf(member: PsiElement): Pair<PsiElement, String>? =
        generateSequence(member.parent) { it.parent }
            .takeWhile { it !is PsiFile }
            .filter(AsnDocCommentTargetSupport::isDocumentable)
            .mapNotNull { owner ->
                val comment = commentOf(owner) ?: return@mapNotNull null
                val name = AsnDocCommentTargetSupport.fieldsOf(comment).firstOrNull { it.second == member }?.first
                name?.let { comment to it }
            }
            .firstOrNull()

    /** The name of the module [element] is written in or is, or `null`. */
    fun moduleNameOf(element: PsiElement): String? =
        generateSequence(element) { it.parent }
            .firstOrNull(::isModule)
            ?.node?.findChildByType(AsnTypes.MODULE_IDENTIFIER)?.firstChildNode?.text

    /**
     * [element] in one line without comments, up to its first brace and not longer than 120 characters; for a module
     * its name followed by `DEFINITIONS`.
     */
    fun headOf(element: PsiElement): String {
        if (isModule(element)) return "${moduleNameOf(element).orEmpty()} DEFINITIONS"
        val text = StringBuilder()
        val end = element.textRange.endOffset
        var leaf: PsiElement? = PsiTreeUtil.getDeepestFirst(element)
        var cut = false
        while (leaf != null && leaf.textRange.startOffset < end) {
            if (leaf.node?.elementType == AsnTypes.LBRACE) {
                cut = true
                break
            }
            text.append(if (leaf is PsiComment || leaf is PsiWhiteSpace) " " else leaf.text)
            leaf = PsiTreeUtil.nextLeaf(leaf)
        }
        var head = text.toString().replace(BLANKS, " ").trim()
        if (cut && head.endsWith("::=")) head += " {…}"
        return if (head.length > MAX_HEAD_LENGTH) head.take(MAX_HEAD_LENGTH - 1) + "…" else head
    }

    private fun isModule(element: PsiElement): Boolean = element.node?.elementType == AsnTypes.MODULE_DEFINITION
}
