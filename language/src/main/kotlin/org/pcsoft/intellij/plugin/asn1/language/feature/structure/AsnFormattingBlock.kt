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

package org.pcsoft.intellij.plugin.asn1.language.feature.structure

import com.intellij.formatting.Block
import com.intellij.formatting.ChildAttributes
import com.intellij.formatting.Indent
import com.intellij.formatting.Spacing
import com.intellij.lang.ASTNode
import com.intellij.psi.TokenType
import com.intellij.psi.formatter.common.AbstractBlock
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * A block of the formatting model: one node of the PSI tree, without whitespace and without empty nodes. It decides
 * the whitespace between its children ([getSpacing]) and the indent of each child ([AsnFormattingBlock] of the
 * child).
 *
 * The formatter changes whitespace only, never a token: the content of a string stays as it is, it is a single
 * token. What is laid out is
 * * the module header: the object identifier, the elements behind `DEFINITIONS`, `::=` and `BEGIN`, as chosen in the
 *   code style settings,
 * * the module body: every value assignment in a line of its own, indented by one indent, `END` without indent,
 * * the space around every `::=`,
 * * the lines between braces, indented by one indent (everything else inside a value assignment keeps its line breaks
 *   and its spaces).
 *
 * Works on incomplete trees: a node that is not known is not touched, a missing child is simply not there.
 */
internal class AsnFormattingBlock(
    node: ASTNode,
    private val blockIndent: Indent,
    private val options: AsnFormattingOptions,
) : AbstractBlock(node, null, null) {
    /**
     * The children as blocks, each with the indent it has inside this block.
     */
    override fun buildChildren(): List<Block> {
        val children = ArrayList<Block>()
        var insideBraces = false
        var child = myNode.firstChildNode
        while (child != null) {
            if (!isIgnored(child)) {
                children += AsnFormattingBlock(child, indentOfChild(child, insideBraces), options)
                if (child.elementType == AsnTypes.LBRACE) {
                    insideBraces = true
                } else if (child.elementType == AsnTypes.RBRACE) {
                    insideBraces = false
                }
            }
            child = child.treeNext
        }
        return children
    }

    /**
     * The indent of this block inside its parent.
     */
    override fun getIndent(): Indent = blockIndent

    /**
     * A block without children is a leaf, e.g. every token.
     */
    override fun isLeaf(): Boolean = myNode.firstChildNode == null

    /**
     * The whitespace between the two neighbors [child1] and [child2] of this block, `null` to leave it as it is.
     */
    override fun getSpacing(child1: Block?, child2: Block): Spacing? {
        val left = (child1 as? AsnFormattingBlock)?.node ?: return null
        val right = (child2 as? AsnFormattingBlock)?.node ?: return null
        return when (myNode.elementType) {
            AsnTypes.MODULE_DEFINITION -> moduleSpacing(left, right)
            AsnTypes.MODULE_BODY -> bodySpacing(left, right)
            AsnTypes.MODULE_IDENTIFIER -> commentSpacing(left, right) ?: oneSpace()
            AsnTypes.DEFINITIVE_IDENTIFIER ->
                commentSpacing(left, right) ?: if (options.oidWrap == AsnOidWrap.WRAPPED) lineBreak() else oneSpace()

            AsnTypes.DEFINITIVE_NAME_AND_NUMBER_FORM -> commentSpacing(left, right) ?: noSpace()
            AsnTypes.ENCODING_REFERENCE_DEFAULT, AsnTypes.TAG_DEFAULT, AsnTypes.EXTENSION_DEFAULT ->
                commentSpacing(left, right) ?: oneSpace()

            else -> if (myNode.treeParent == null) fileSpacing(left, right) else commentSpacing(left, right) ?: assignSpacing(left, right)
        }
    }

    /**
     * The indent of a line typed (Enter) at [newChildIndex]: one indent inside the module body, behind `BEGIN` and
     * between braces, e.g. in a structure that is not yet closed.
     */
    override fun getChildAttributes(newChildIndex: Int): ChildAttributes {
        val previous = (subBlocks.getOrNull(newChildIndex - 1) as? AsnFormattingBlock)?.node?.elementType
        val indented = when (myNode.elementType) {
            AsnTypes.MODULE_BODY -> true
            AsnTypes.MODULE_DEFINITION ->
                previous == AsnTypes.BEGIN || previous == AsnTypes.MODULE_BODY ||
                    (isWrapped() && (previous == AsnTypes.DEFINITIONS || previous in DEFAULTS))

            else -> isInsideBraces(newChildIndex)
        }
        return ChildAttributes(if (indented) Indent.getNormalIndent() else Indent.getNoneIndent(), null)
    }

    private fun isInsideBraces(beforeIndex: Int): Boolean {
        var inside = false
        for (block in subBlocks.take(beforeIndex)) {
            when ((block as? AsnFormattingBlock)?.node?.elementType) {
                AsnTypes.LBRACE -> inside = true
                AsnTypes.RBRACE -> inside = false
            }
        }
        return inside
    }

    private fun isIgnored(node: ASTNode): Boolean = node.elementType == TokenType.WHITE_SPACE || node.textLength == 0

    private fun indentOfChild(child: ASTNode, insideBraces: Boolean): Indent = when (myNode.elementType) {
        AsnTypes.MODULE_BODY -> Indent.getNormalIndent()
        AsnTypes.MODULE_DEFINITION -> moduleChildIndent(child)
        else -> if (insideBraces && child.elementType != AsnTypes.RBRACE) Indent.getNormalIndent() else Indent.getNoneIndent()
    }

    /**
     * The elements behind `DEFINITIONS` are indented while they are wrapped. A comment is indented like the part it
     * stands in: with the elements (wrapped) or with the module body.
     */
    private fun moduleChildIndent(child: ASTNode): Indent = when {
        child.elementType in DEFAULTS -> if (isWrapped()) Indent.getNormalIndent() else Indent.getNoneIndent()
        isComment(child) -> when (zoneOfComment(child)) {
            AsnTypes.BEGIN -> Indent.getNormalIndent()
            AsnTypes.DEFINITIONS -> if (isWrapped()) Indent.getNormalIndent() else Indent.getNoneIndent()
            else -> Indent.getNoneIndent()
        }

        else -> Indent.getNoneIndent()
    }

    /**
     * The part of the module header [comment] stands in: the last of `BEGIN`, `DEFINITIONS`, `::=` and `END` in front of
     * it, `null` in front of the first of them.
     */
    private fun zoneOfComment(comment: ASTNode): IElementType? {
        var previous = comment.treePrev
        while (previous != null) {
            val type = previous.elementType
            if (type == AsnTypes.BEGIN || type == AsnTypes.DEFINITIONS || type == AsnTypes.ASSIGN || type == AsnTypes.END) {
                return type
            }
            previous = previous.treePrev
        }
        return null
    }

    /**
     * Whether the elements behind `DEFINITIONS` are wrapped into lines of their own, depending on the setting and on how
     * many of them there are.
     */
    private fun isWrapped(): Boolean {
        val count = generateSequence(myNode.firstChildNode) { it.treeNext }.count { it.elementType in DEFAULTS }
        return when (options.definitionsWrap) {
            AsnDefinitionsWrap.SINGLE_LINE -> false
            AsnDefinitionsWrap.SINGLE_LINE_IF_ONE -> count >= 2
            AsnDefinitionsWrap.ALWAYS_WRAPPED -> count >= 1
        }
    }

    // ---------------------------------------------------------------------------------------------------------
    // Spacing
    // ---------------------------------------------------------------------------------------------------------

    private fun oneSpace(): Spacing = Spacing.createSpacing(1, 1, 0, false, 0)

    private fun noSpace(): Spacing = Spacing.createSpacing(0, 0, 0, false, 0)

    private fun lineBreak(): Spacing = Spacing.createSpacing(0, 0, 1, true, options.keepBlankLines)

    private fun keepLineBreaks(spaces: Int): Spacing = Spacing.createSpacing(spaces, spaces, 0, true, options.keepBlankLines)

    private fun isComment(node: ASTNode): Boolean =
        node.elementType == AsnTypes.LINE_COMMENT || node.elementType == AsnTypes.BLOCK_COMMENT

    /**
     * The spacing next to a comment, `null` if neither [left] nor [right] is one: a line comment is always followed by a
     * line break, otherwise the line breaks next to a comment stay as they are and a space is kept.
     */
    private fun commentSpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        left.elementType == AsnTypes.LINE_COMMENT -> lineBreak()
        isComment(left) || isComment(right) -> keepLineBreaks(1)
        else -> null
    }

    /**
     * The space around `::=`, in a value assignment: a line break there stays as it is.
     */
    private fun assignSpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        left.elementType != AsnTypes.ASSIGN && right.elementType != AsnTypes.ASSIGN -> null
        options.spaceAroundAssign -> keepLineBreaks(1)
        else -> keepLineBreaks(0)
    }

    /**
     * The space around `::=` in the module header, where the parts are joined to one line.
     */
    private fun headerAssignSpacing(): Spacing = if (options.spaceAroundAssign) oneSpace() else noSpace()

    /**
     * Every module starts in a line of its own.
     */
    private fun fileSpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        right.elementType == AsnTypes.MODULE_DEFINITION && left.elementType != AsnTypes.BLOCK_COMMENT -> lineBreak()
        else -> commentSpacing(left, right)
    }

    /**
     * Inside the module definition: the module identifier, `DEFINITIONS`, its elements, `::=`, `BEGIN`, the module body
     * and `END`. The body and `END` always start a line, the other parts as chosen in the settings.
     */
    private fun moduleSpacing(left: ASTNode, right: ASTNode): Spacing? {
        val l = left.elementType
        val r = right.elementType
        return when {
            r == AsnTypes.MODULE_BODY || r == AsnTypes.END -> lineBreak()
            r == AsnTypes.BEGIN && options.beginWrap == AsnBeginWrap.NEW_LINE -> lineBreak()
            isWrapped() && (r == AsnTypes.DEFINITIONS || r in DEFAULTS || r == AsnTypes.ASSIGN) -> lineBreak()
            else -> commentSpacing(left, right) ?: when {
                r == AsnTypes.ASSIGN || (l == AsnTypes.ASSIGN && r == AsnTypes.BEGIN) -> headerAssignSpacing()
                l == AsnTypes.BEGIN -> lineBreak()
                (l == AsnTypes.MODULE_IDENTIFIER || l == AsnTypes.DEFINITIONS || l in DEFAULTS) &&
                    (r == AsnTypes.DEFINITIONS || r in DEFAULTS) -> oneSpace()

                else -> null
            }
        }
    }

    /**
     * Inside the module body: every value assignment starts a line. Other text, e.g. what is not parsed yet, keeps its
     * line breaks, only the space around `::=` is set.
     */
    private fun bodySpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        right.elementType == AsnTypes.VALUE_ASSIGNMENT && left.elementType != AsnTypes.BLOCK_COMMENT -> lineBreak()
        else -> commentSpacing(left, right) ?: assignSpacing(left, right)
    }

    private companion object {
        /**
         * The types of the elements behind `DEFINITIONS`.
         */
        val DEFAULTS = setOf(AsnTypes.ENCODING_REFERENCE_DEFAULT, AsnTypes.TAG_DEFAULT, AsnTypes.EXTENSION_DEFAULT)
    }
}
