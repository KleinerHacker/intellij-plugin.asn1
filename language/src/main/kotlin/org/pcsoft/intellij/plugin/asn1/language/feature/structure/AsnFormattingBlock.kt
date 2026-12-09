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
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnOidWrap

/**
 * A block of the formatting model: one node of the PSI tree, without whitespace and without empty nodes. It decides
 * the whitespace between its children ([getSpacing]) and the indent of each child ([AsnFormattingBlock] of the
 * child).
 *
 * The formatter changes whitespace only, never a token: the content of a string stays as it is, it is a single
 * token. What is laid out is
 * * the module header: the object identifier (in the line of the module name or in a line of its own, in one line or
 *   one component per line), `DEFINITIONS` (in the line of the module name or in a line of its own),
 *   the elements behind it, `::=` (in a line of its own or behind the part in front of it) and `BEGIN`, as chosen in
 *   the code style settings,
 * * the module body: every value assignment in a line of its own, indented by one indent, `END` without indent,
 *   the set number of blank lines behind `BEGIN` and in front of `END` (more of them are removed or kept, as chosen;
 *   an empty module has none),
 * * the space around every `::=`,
 * * the space next to every brace and parenthesis: within the pair (`{ a }` or `{a}`, `( a )` or `(a)`), within an
 *   empty pair (`{ }` or `{}`, `( )` or `()`) and in front of an opening one (`SEQUENCE {` or `SEQUENCE{`,
 *   `INTEGER (1..10)` or `INTEGER(1..10)`, `iso (1)` or `iso(1)`); two braces or parentheses in a row follow the space
 *   within the pair, and in front of an opening one that stands behind another opening one, behind a comma or behind
 *   `::=` the space is not set again, so there are never two spaces,
 * * the lines between braces, indented by one indent (everything else inside a value assignment keeps its line breaks
 *   and its spaces); a brace or parenthesis that starts a line gets no space in front of it.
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
            AsnTypes.MODULE_IDENTIFIER ->
                commentSpacing(left, right) ?: oidPositionSpacing(right) ?: joinedBeforeOpeningSpacing(left, right) ?: oneSpace()
            AsnTypes.DEFINITIVE_IDENTIFIER ->
                commentSpacing(left, right) ?: if (options.oidWrap == AsnOidWrap.WRAPPED) {
                    lineBreak()
                } else {
                    joinedBracketSpacing(left, right) ?: oneSpace()
                }

            AsnTypes.DEFINITIVE_NAME_AND_NUMBER_FORM ->
                commentSpacing(left, right) ?: joinedBracketSpacing(left, right) ?: joinedBeforeOpeningSpacing(left, right) ?: noSpace()

            AsnTypes.ENCODING_REFERENCE_DEFAULT, AsnTypes.TAG_DEFAULT, AsnTypes.EXTENSION_DEFAULT ->
                commentSpacing(left, right) ?: oneSpace()

            else -> if (myNode.treeParent == null) {
                fileSpacing(left, right)
            } else {
                bracketAndAssignSpacing(left, right)
            }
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
     * The number of spaces that stand between [left] and [right] because of a brace or a parenthesis, `null` if neither
     * is the opening one on the left or the closing one on the right. Decided in this order:
     * * an empty pair, `{}` or `()`: the setting for empty braces or empty parentheses,
     * * everything else, also two braces or two parentheses in a row (`{ {`, `} }`): the setting for the space within
     *   braces or within parentheses; of a mixed pair (`{(`, `)}`) the one of the outer brace or parenthesis.
     */
    private fun spacesNextToBrackets(left: ASTNode, right: ASTNode): Int? {
        val l = left.elementType
        val r = right.elementType
        val spaces = when {
            l == AsnTypes.LBRACE && r == AsnTypes.RBRACE -> options.spaceInEmptyBraces
            l == AsnTypes.LPAREN && r == AsnTypes.RPAREN -> options.spaceInEmptyParentheses
            l == AsnTypes.LBRACE || r == AsnTypes.RBRACE -> options.spaceWithinBraces
            l == AsnTypes.LPAREN || r == AsnTypes.RPAREN -> options.spaceWithinParentheses
            else -> return null
        }
        return if (spaces) 1 else 0
    }

    /**
     * The number of spaces in front of [right] if it starts with an opening brace or parenthesis, `null` if it does not
     * or if the space is not decided here: behind an opening brace or parenthesis the space within the pair decides
     * (so `{ {` never gets a second space), behind a comma, `::=` and other punctuation the text stays as it is or
     * the space around `::=` decides.
     */
    private fun spacesBeforeOpening(left: ASTNode, right: ASTNode): Int? {
        val spaces = when (openingOf(right)) {
            Opening.BRACE -> options.spaceBeforeBraces
            Opening.CONSTRAINT_PARENTHESIS -> options.spaceBeforeConstraintParentheses
            Opening.NUMBER_PARENTHESIS -> options.spaceBeforeNumberParentheses
            null -> return null
        }
        if (lastLeaf(left).elementType in PUNCTUATION) {
            return null
        }
        return if (spaces) 1 else 0
    }

    /**
     * The kind of the opening brace or parenthesis [node] starts with, `null` if it does not start with one or if the
     * kind is unknown (the space in front of it is then left as it is). The kind is the one of the node that owns the
     * brace or parenthesis.
     */
    private fun openingOf(node: ASTNode): Opening? {
        var leaf = node
        while (true) {
            leaf = firstChild(leaf) ?: break
        }
        val owner = leaf.treeParent?.elementType ?: return null
        return when (leaf.elementType) {
            AsnTypes.LBRACE -> Opening.BRACE

            AsnTypes.LPAREN -> when (owner) {
                in CONSTRAINT_PARENTHESIS_OWNERS -> Opening.CONSTRAINT_PARENTHESIS
                in NUMBER_PARENTHESIS_OWNERS -> Opening.NUMBER_PARENTHESIS
                else -> null
            }

            else -> null
        }
    }

    private fun firstChild(node: ASTNode): ASTNode? = generateSequence(node.firstChildNode) { it.treeNext }.firstOrNull { !isIgnored(it) }

    private fun lastLeaf(node: ASTNode): ASTNode {
        var leaf: ASTNode = node
        while (true) {
            leaf = generateSequence(leaf.lastChildNode) { it.treePrev }.firstOrNull { !isIgnored(it) } ?: break
        }
        return leaf
    }

    /**
     * The space next to a brace or a parenthesis, where a line break stays as it is, e.g. in a structure over several
     * lines: within the pair, within an empty pair and in front of an opening one. A brace or parenthesis that starts a
     * line is not given a space in front of it.
     */
    private fun bracketSpacing(left: ASTNode, right: ASTNode): Spacing? =
        (spacesNextToBrackets(left, right) ?: spacesBeforeOpening(left, right))?.let { keepLineBreaks(it) }

    /**
     * The space next to a brace or a parenthesis, where the parts are joined to one line, e.g. in the object identifier
     * of the module header.
     */
    private fun joinedBracketSpacing(left: ASTNode, right: ASTNode): Spacing? =
        spacesNextToBrackets(left, right)?.let { Spacing.createSpacing(it, it, 0, false, 0) }

    /**
     * The space in front of an opening parenthesis, where the parts are joined to one line (`iso(1)` in the object
     * identifier of the module header).
     */
    private fun joinedBeforeOpeningSpacing(left: ASTNode, right: ASTNode): Spacing? =
        spacesBeforeOpening(left, right)?.let { Spacing.createSpacing(it, it, 0, false, 0) }

    /**
     * The space around `::=`, in a value assignment: a line break there stays as it is.
     */
    private fun assignSpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        left.elementType != AsnTypes.ASSIGN && right.elementType != AsnTypes.ASSIGN -> null
        options.spaceAroundAssign -> keepLineBreaks(1)
        else -> keepLineBreaks(0)
    }

    /**
     * What is laid out inside a value assignment and in text that is not parsed: comments, the space next to braces and
     * parentheses and the space around `::=`.
     */
    private fun bracketAndAssignSpacing(left: ASTNode, right: ASTNode): Spacing? =
        commentSpacing(left, right) ?: bracketSpacing(left, right) ?: assignSpacing(left, right)

    /**
     * A line break in front of the object identifier of the module header if it is set to stand in a line of its own,
     * `null` otherwise.
     */
    private fun oidPositionSpacing(right: ASTNode): Spacing? =
        if (right.elementType == AsnTypes.DEFINITIVE_IDENTIFIER && options.oidPosition == AsnOidPosition.NEW_LINE) {
            lineBreak()
        } else {
            null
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
            startsBody(left, right) -> blankLines(options.blankLinesAfterBegin)
            r == AsnTypes.END -> blankLines(if (isInBeginLine(left)) 0 else options.blankLinesBeforeEnd)
            r == AsnTypes.MODULE_BODY -> lineBreak()
            r == AsnTypes.BEGIN && options.beginWrap == AsnBeginWrap.NEW_LINE -> lineBreak()
            r == AsnTypes.DEFINITIONS && options.definitionsPosition == AsnDefinitionsPosition.NEW_LINE -> lineBreak()
            r in DEFAULTS && isWrapped() -> lineBreak()
            r == AsnTypes.ASSIGN && options.assignPosition == AsnAssignPosition.NEW_LINE -> lineBreak()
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
     * A line break with [count] blank lines. More blank lines are removed, or kept if the setting says so.
     */
    private fun blankLines(count: Int): Spacing =
        if (options.keepExtraBlankLines) {
            Spacing.createSpacing(0, 0, count + 1, true, MAX_KEPT_BLANK_LINES)
        } else {
            Spacing.createSpacing(0, 0, count + 1, false, 0)
        }

    /**
     * Whether [node] stands in the line of `BEGIN`: it is `BEGIN` itself or a comment behind it without a line break
     * in between.
     */
    private fun isInBeginLine(node: ASTNode): Boolean {
        var current: ASTNode? = node
        while (current != null) {
            if (current.elementType == AsnTypes.BEGIN) {
                return true
            }
            if (!isComment(current)) {
                return false
            }
            var previous = current.treePrev ?: return false
            if (previous.elementType == TokenType.WHITE_SPACE) {
                if (previous.text.contains('\n')) {
                    return false
                }
                previous = previous.treePrev ?: return false
            }
            current = previous
        }
        return false
    }

    /**
     * Whether [right] is the first thing of the module body, behind the line of `BEGIN` ([left]): the module body itself
     * or a comment that stands in a line of its own. A comment in the line of `BEGIN` is no start.
     */
    private fun startsBody(left: ASTNode, right: ASTNode): Boolean = isInBeginLine(left) && when {
        right.elementType == AsnTypes.MODULE_BODY -> true
        isComment(right) -> left.elementType == AsnTypes.LINE_COMMENT || hasLineBreakBefore(right)
        else -> false
    }

    private fun hasLineBreakBefore(node: ASTNode): Boolean {
        val previous = node.treePrev
        return previous != null && previous.elementType == TokenType.WHITE_SPACE && previous.text.contains('\n')
    }

    /**
     * Inside the module body: every value assignment starts a line. Other text, e.g. what is not parsed yet, keeps its
     * line breaks, only the space around `::=` and next to braces and parentheses is set.
     */
    private fun bodySpacing(left: ASTNode, right: ASTNode): Spacing? = when {
        right.elementType == AsnTypes.VALUE_ASSIGNMENT && left.elementType != AsnTypes.BLOCK_COMMENT -> lineBreak()
        else -> bracketAndAssignSpacing(left, right)
    }

    /**
     * The kinds of opening braces and parentheses, each with an option for the space in front of it.
     */
    private enum class Opening {
        /** The `{`, the same everywhere: `SEQUENCE {`, `ids { 1 2 }`, `M { iso(1) }`. */
        BRACE,

        /** The `(` of a constraint: `INTEGER (1..10)`. */
        CONSTRAINT_PARENTHESIS,

        /** The `(` of a name with its number: `iso (1)`, `red (0)`. */
        NUMBER_PARENTHESIS,
    }

    private companion object {
        /**
         * The number of blank lines that are kept behind `BEGIN` and in front of `END` if more of them are kept: no limit
         * in practice.
         */
        const val MAX_KEPT_BLANK_LINES = 1000

        /**
         * The types of the elements behind `DEFINITIONS`.
         */
        val DEFAULTS = setOf(AsnTypes.ENCODING_REFERENCE_DEFAULT, AsnTypes.TAG_DEFAULT, AsnTypes.EXTENSION_DEFAULT)

        /**
         * The nodes that own the parentheses of a constraint.
         */
        val CONSTRAINT_PARENTHESIS_OWNERS = setOf(AsnTypes.CONSTRAINT, AsnTypes.PARENTHESIZED_ELEMENTS)

        /**
         * The nodes that own the parentheses of a name with its number.
         */
        val NUMBER_PARENTHESIS_OWNERS = setOf(
            AsnTypes.NAME_AND_NUMBER_FORM, AsnTypes.DEFINITIVE_NAME_AND_NUMBER_FORM, AsnTypes.NAMED_BIT, AsnTypes.ENUMERATION_ITEM,
        )

        /**
         * The tokens behind which the space in front of an opening brace or parenthesis is not set: they have a space
         * rule of their own (`::=`, the opening brace or parenthesis) or separate elements (comma and the operators of
         * a constraint).
         */
        val PUNCTUATION = setOf(
            AsnTypes.COMMA, AsnTypes.ASSIGN, AsnTypes.LBRACE, AsnTypes.LPAREN, AsnTypes.PIPE, AsnTypes.CARET, AsnTypes.COLON,
            AsnTypes.EXCLAMATION, AsnTypes.RANGE, AsnTypes.ELLIPSIS, AsnTypes.LESS, AsnTypes.MINUS,
        )
    }
}
