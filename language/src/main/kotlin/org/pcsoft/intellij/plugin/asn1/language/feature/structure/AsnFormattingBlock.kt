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

import com.intellij.formatting.Alignment
import com.intellij.formatting.Block
import com.intellij.formatting.ChildAttributes
import com.intellij.formatting.Indent
import com.intellij.formatting.Spacing
import com.intellij.formatting.Wrap
import com.intellij.formatting.WrapType
import com.intellij.lang.ASTNode
import com.intellij.psi.TokenType
import com.intellij.psi.formatter.common.AbstractBlock
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnAssignPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnBeginWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsPosition
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnDefinitionsWrap
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListGroup
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListSection
import org.pcsoft.intellij.plugin.asn1.language.settings.AsnListWrap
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
 * * the module body: every value assignment and every type assignment in a line of its own, indented by one indent,
 *   `END` without indent, the set number of blank lines behind `BEGIN` and in front of `END` (more of them are removed
 *   or kept, as chosen; an empty module has none), and the set number of blank lines before and behind an assignment
 *   whose type is a structure, an enumeration or a bit string with a list (between two of them it is the greater
 *   number, never both added); the type of a type assignment is laid out exactly like the one of a value assignment,
 * * the space around every `::=`,
 * * an information object class assignment: the fields of its `CLASS` like the components of a `SEQUENCE`, the
 *   `WITH SYNTAX` list in phrases (a phrase ends in a field or in an optional `[ ]` group, and every phrase stands in a
 *   line of its own while the list is wrapped), no space behind an ampersand, and the space within, before and within
 *   empty brackets of an optional group, which keeps its line breaks,
 * * an information object assignment: the body in phrases, like the `WITH SYNTAX` list (a phrase is a setting of the raw
 *   notation, or the words and values from a word of the class's syntax up to the next one), every phrase in a line of
 *   its own while the body is wrapped; the parts of one phrase stay in one line, are wrapped if they do not fit, are
 *   always wrapped or are wrapped above a number of parts, as chosen; no space behind an ampersand. The raw notation
 *   ([AsnListGroup.OBJECT_RAW]) and the notation of `WITH SYNTAX` ([AsnListGroup.OBJECT_SYNTAX]) have the same options,
 *   each with its own values: the notation a body is written in decides which of them is used (see [groupOf]),
 * * the space next to every brace and parenthesis: within the pair (`{ a }` or `{a}`, `( a )` or `(a)`), within an
 *   empty pair (`{ }` or `{}`, `( )` or `()`) and in front of an opening one (`SEQUENCE {` or `SEQUENCE{`,
 *   `INTEGER (1..10)` or `INTEGER(1..10)`, `iso (1)` or `iso(1)`); two braces or parentheses in a row follow the space
 *   within the pair, and in front of an opening one that stands behind another opening one, behind a comma or behind
 *   `::=` the space is not set again, so there are never two spaces,
 * * the lists between braces ([AsnListGroup]): the components of `SEQUENCE`, `SET` and `CHOICE`, the items of
 *   `ENUMERATED`, the named bits of `BIT STRING`, the values of all of them, the arcs of an object identifier value and
 *   the list of `WITH COMPONENTS`. Every group is laid out as chosen: always in one line, wrapped if the list does not fit
 *   into the right margin, wrapped above a number of elements or always wrapped; wrapped means `{`, one element per line,
 *   indented, and `}` in a line of its own. An empty list is never wrapped,
 * * the columns of a wrapped list whose elements have more than one part, if the code style says so (see the settings
 *   of the sets of groups in `AsnCodeStyleSettings`): the name, the type (or value, or constraint) and the
 *   modifiers (`OPTIONAL`, `DEFAULT`, `UNIQUE`, `PRESENT`, ...) of a component, a named value, a class field or an
 *   element of `WITH COMPONENTS`, and the words of a phrase of a `WITH SYNTAX` list, each start in the same column in
 *   every line of the list. The names start every line and are not moved; a row stays out of the columns behind a part
 *   that is itself wrapped over several lines or stands behind a comment,
 * * the space around the operators of a constraint (`..`, `|`, `^`, `!`), the comma and the colon, and none behind a
 *   minus sign,
 * * a tag: always in one line (a line break inside it is removed, a block comment inside it is joined), no space
 *   inside its brackets, one space between its class and its number (`[APPLICATION 5]`), and one space behind it in
 *   front of its mode and its type (`[0] IMPLICIT INTEGER`); only a line comment inside it ends the line,
 * * exactly one space between any other two tokens of a line (a line break stays as it is).
 *
 * Strings, binary values, comments and text that is not parsed are never touched by the last rule. Works on incomplete
 * trees: a node that is not known is not touched, a missing child is simply not there.
 *
 * @param columns The alignments of the columns of the list this block is an element of, shared by all elements of the
 * list and extended on demand; `null` for every block that is no element of a list that is aligned in columns.
 */
internal class AsnFormattingBlock(
    node: ASTNode,
    private val blockIndent: Indent,
    private val options: AsnFormattingOptions,
    wrap: Wrap? = null,
    alignment: Alignment? = null,
    private val columns: MutableList<Alignment>? = null,
) : AbstractBlock(node, wrap, alignment) {
    /**
     * The state of the row of a table while its parts are given their column: the parts are counted in the order they
     * stand.
     */
    private class Row {
        /** Whether the part of the row behind the name (the type, the value or the constraint) has been seen. */
        var bodySeen = false

        /** The number of modifiers seen. */
        var modifiers = 0

        /** The number of words seen in a phrase of a `WITH SYNTAX` list. */
        var words = 0

        /** Whether a part of the row is wrapped over several lines, which takes the rest of the row out of the columns. */
        var broken = false
    }

    /**
     * The children as blocks, each with the indent it has inside this block. The elements of a list that is wrapped if it
     * is too long share one wrap, so the formatter wraps all of them or none. The elements of a list that is aligned in
     * columns share the alignments of the columns.
     */
    override fun buildChildren(): List<Block> {
        val children = ArrayList<Block>()
        val listWrap = createListWrap()
        val listColumns = createListColumns()
        val isObject = myNode.elementType == AsnTypes.OBJECT_BODY
        val isSet = myNode.elementType == AsnTypes.OBJECT_SET_BODY
        val objectGroup = if (isObject) objectGroupOf(myNode) else AsnListGroup.OBJECT_SYNTAX
        val phrases = myNode.elementType == AsnTypes.SYNTAX_LIST || isObject
        val starts = if (isObject) objectPhraseStarts(myNode) else emptySet()
        val settingKind = if (myNode.elementType == AsnTypes.OBJECT_FIELD_SETTING) {
            phraseKind(settingPartCount(myNode), AsnListGroup.OBJECT_RAW)
        } else {
            PhraseKind.ONE_LINE
        }
        val opener = openerOfThis()
        val closer = closerOfThis()
        var insideBraces = false
        var startsPhrase = true
        var kind = PhraseKind.ONE_LINE
        var phraseWrap: Wrap? = null
        var previous: ASTNode? = null
        val row = Row()
        var child = myNode.firstChildNode
        while (child != null) {
            if (!isIgnored(child)) {
                val begins = if (isObject) child in starts else startsPhrase
                val inPhrase = phrases && isElement(child) && !isCommaWord(child)
                // The operator of an object set stays at the end of its line, only the operands start one.
                val target = isElement(child) && (!phrases || (begins && !isCommaWord(child))) &&
                    !(isSet && child.elementType == AsnTypes.OBJECT_SET_OPERATOR)
                val listLevelWrap = if (listWrap != null && (target || child.elementType == AsnTypes.RBRACE)) listWrap else null
                if (inPhrase && begins) {
                    row.words = 0
                    row.broken = false
                    if (isObject) {
                        kind = phraseKind(partCount(child, starts), objectGroup)
                        phraseWrap = if (kind == PhraseKind.IF_LONG) Wrap.createWrap(WrapType.CHOP_DOWN_IF_LONG, true) else null
                        // A phrase that is wrapped for sure takes no part in the columns.
                        row.broken = kind == PhraseKind.WRAPPED
                    }
                }
                val partWrap = when {
                    isObject && inPhrase && !begins -> when (kind) {
                        PhraseKind.IF_LONG -> phraseWrap
                        PhraseKind.WRAPPED -> Wrap.createWrap(WrapType.ALWAYS, true)
                        PhraseKind.ONE_LINE -> null
                    }

                    settingKind != PhraseKind.ONE_LINE && isValuePart(child) ->
                        Wrap.createWrap(if (settingKind == PhraseKind.WRAPPED) WrapType.ALWAYS else WrapType.NORMAL, true)

                    else -> null
                }
                val afterComment = previous != null && isComment(previous)
                val alignment = when {
                    columns != null -> elementCellAlignment(columns, child, row, afterComment)
                    listColumns != null && phrases -> phraseCellAlignment(listColumns, child, row, afterComment)
                    else -> null
                }
                val elementColumns = when {
                    listColumns == null || child.elementType !in TABLE_ELEMENTS -> null
                    !phrases -> listColumns
                    isObject && kind != PhraseKind.WRAPPED -> listColumns
                    else -> null
                }
                val indent = when {
                    partWrap == null -> indentOfChild(child, insideBraces)
                    isObject -> Indent.getContinuationIndent()
                    else -> Indent.getNormalIndent()
                }
                children += AsnFormattingBlock(child, indent, options, listLevelWrap ?: partWrap, alignment, elementColumns)
                if (child.elementType == opener) {
                    insideBraces = true
                } else if (child.elementType == closer) {
                    insideBraces = false
                }
                if (phrases && !isObject && isElement(child)) {
                    startsPhrase = endsPhrase(child)
                }
                previous = child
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
     * The whitespace between the two neighbors [child1] and [child2] of this block, `null` to leave it as it is. In front
     * of a part that is aligned in a column the spaces are not limited, so the formatter can fill up to the column.
     */
    override fun getSpacing(child1: Block?, child2: Block): Spacing? {
        val base = baseSpacing(child1, child2)
        val right = child2 as? AsnFormattingBlock ?: return base
        val left = (child1 as? AsnFormattingBlock)?.node ?: return base
        return if (right.alignment != null) columnSpacing(left, right.node) else base
    }

    private fun baseSpacing(child1: Block?, child2: Block): Spacing? {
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

            AsnTypes.TAG -> if (isError(left) || isError(right)) null else tagSpacing(left, right)

            TokenType.ERROR_ELEMENT, AsnTypes.STRING_VALUE, AsnTypes.BINARY_VALUE -> null

            AsnTypes.SYNTAX_GROUP -> syntaxGroupSpacing(left, right)

            AsnTypes.OBJECT_FIELD_SETTING -> settingSpacing(left, right)

            AsnTypes.OBJECT_SET_GROUP -> setGroupSpacing(left, right)

            in LIST_GROUPS.keys -> listSpacing(left, right)

            else -> if (myNode.treeParent == null) {
                fileSpacing(left, right)
            } else {
                contentSpacing(left, right)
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
        val opener = openerOfThis()
        val closer = closerOfThis()
        for (block in subBlocks.take(beforeIndex)) {
            when ((block as? AsnFormattingBlock)?.node?.elementType) {
                opener -> inside = true
                closer -> inside = false
            }
        }
        return inside
    }

    /**
     * The token that opens the content of this node: `[` for a group of a `WITH SYNTAX` list, `{` for everything else.
     */
    private fun openerOfThis(): IElementType =
        if (myNode.elementType == AsnTypes.SYNTAX_GROUP) AsnTypes.LBRACKET else AsnTypes.LBRACE

    /**
     * The token that closes the content of this node: `]` for a group of a `WITH SYNTAX` list, `}` for everything else.
     */
    private fun closerOfThis(): IElementType =
        if (myNode.elementType == AsnTypes.SYNTAX_GROUP) AsnTypes.RBRACKET else AsnTypes.RBRACE

    private fun isIgnored(node: ASTNode): Boolean = node.elementType == TokenType.WHITE_SPACE || node.textLength == 0

    private fun indentOfChild(child: ASTNode, insideBraces: Boolean): Indent = when (myNode.elementType) {
        AsnTypes.MODULE_BODY -> Indent.getNormalIndent()
        AsnTypes.MODULE_DEFINITION -> moduleChildIndent(child)
        else -> if (insideBraces && child.elementType != closerOfThis()) Indent.getNormalIndent() else Indent.getNoneIndent()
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
    // Lists between braces
    // ---------------------------------------------------------------------------------------------------------

    /**
     * The group of the settings of [list], `null` if it is no list between braces. The body of an object is laid out by the
     * group of the notation it is written in ([objectGroupOf]), every other list by the one of its node type.
     */
    private fun groupOf(list: ASTNode): AsnListGroup? =
        if (list.elementType == AsnTypes.OBJECT_BODY) objectGroupOf(list) else LIST_GROUPS[list.elementType]

    /**
     * The group of the body of an object: [AsnListGroup.OBJECT_RAW] if it is written in the raw notation (it has a
     * setting like `&code 1`), [AsnListGroup.OBJECT_SYNTAX] for the notation of `WITH SYNTAX` and for everything that
     * cannot be told (an empty body, a body without a class).
     */
    private fun objectGroupOf(body: ASTNode): AsnListGroup =
        if (isRawBody(body)) AsnListGroup.OBJECT_RAW else AsnListGroup.OBJECT_SYNTAX

    /**
     * Whether the body of an object is written in the raw notation: one of its items is a setting.
     */
    private fun isRawBody(body: ASTNode): Boolean =
        generateSequence(body.firstChildNode) { it.treeNext }.any { it.elementType == AsnTypes.OBJECT_FIELD_SETTING }

    /**
     * Whether [node] is an element of a list: not a brace, a comma, a comment or a part of the tree that is in error.
     */
    private fun isElement(node: ASTNode): Boolean =
        !isIgnored(node) && node.elementType !in LIST_PUNCTUATION && !isComment(node) && node.elementType != TokenType.ERROR_ELEMENT

    /**
     * The number of elements of [list] (this node by default), its direct children only.
     */
    private fun elementCount(list: ASTNode = myNode): Int {
        val elements = generateSequence(list.firstChildNode) { it.treeNext }.filter { isElement(it) }.toList()
        if (list.elementType == AsnTypes.OBJECT_SET_BODY) {
            // The body of an object set is counted in operands: the objects, the sets, the groups and the inline objects.
            return elements.count { it.elementType in SET_OPERANDS }
        }
        if (list.elementType == AsnTypes.OBJECT_BODY) {
            // The body of an object is counted in phrases, at least one.
            return if (elements.isEmpty()) 0 else maxOf(1, objectPhraseStarts(list).size)
        }
        if (list.elementType != AsnTypes.SYNTAX_LIST || elements.isEmpty()) {
            return elements.size
        }
        // A `WITH SYNTAX` list is counted in phrases: the fields and groups it refers to, at least one.
        return maxOf(1, elements.count { it.elementType == AsnTypes.SYNTAX_FIELD_REF || it.elementType == AsnTypes.SYNTAX_GROUP })
    }

    /**
     * Whether [node] is a comma of a `WITH SYNTAX` list or of the body of an object, which is a word of it and no
     * punctuation of the list.
     */
    private fun isCommaWord(node: ASTNode): Boolean =
        (node.elementType == AsnTypes.SYNTAX_WORD || node.elementType == AsnTypes.OBJECT_WORD) &&
            firstLeaf(node).elementType == AsnTypes.COMMA

    /**
     * Whether [node] ends a phrase of a `WITH SYNTAX` list: a field, an optional group or a comma.
     */
    private fun endsPhrase(node: ASTNode): Boolean =
        node.elementType == AsnTypes.SYNTAX_FIELD_REF || node.elementType == AsnTypes.SYNTAX_GROUP || isCommaWord(node)

    /**
     * Whether [list] (this node by default) is wrapped for sure: always wrapped, or wrapped above the number of elements
     * set. A list that is wrapped only if it is too long is not decided here, the formatter does it ([createListWrap]). An
     * empty list is never wrapped.
     */
    private fun isListWrapped(list: ASTNode = myNode): Boolean {
        val group = groupOf(list) ?: return false
        val option = options.listWrap(group)
        val count = elementCount(list)
        return when (option.wrap) {
            AsnListWrap.SINGLE_LINE, AsnListWrap.WRAP_IF_LONG -> false
            AsnListWrap.WRAP_ABOVE_COUNT -> count > option.count
            AsnListWrap.ALWAYS_WRAPPED -> count >= 1
        }
    }

    /**
     * Whether [list] may be wrapped: it is wrapped for sure ([isListWrapped]) or only if it is too long, which only the
     * formatter knows.
     */
    private fun mayBeWrapped(list: ASTNode): Boolean {
        val group = groupOf(list) ?: return false
        return isListWrapped(list) || (options.listWrap(group).wrap == AsnListWrap.WRAP_IF_LONG && elementCount(list) > 0)
    }

    /**
     * The wrap the elements and the closing brace of this list share if it is wrapped only if it is too long: all of them
     * are wrapped as soon as one does not fit into the right margin. `null` for every other node and layout.
     */
    private fun createListWrap(): Wrap? {
        val group = groupOf(myNode) ?: return null
        if (options.listWrap(group).wrap != AsnListWrap.WRAP_IF_LONG || elementCount() == 0) {
            return null
        }
        return Wrap.createWrap(WrapType.CHOP_DOWN_IF_LONG, true)
    }

    /**
     * The whitespace inside a list between braces. A wrapped list has a line break behind `{`, behind every comma (between
     * the arcs of an object identifier) and in front of `}`, a list in one line has the spaces of the settings and no line
     * break at all. A comment keeps its line breaks, behind a line comment there is always one.
     */
    private fun listSpacing(left: ASTNode, right: ASTNode): Spacing? {
        if (isError(left) || isError(right)) {
            return bracketAndAssignSpacing(left, right)
        }
        commentSpacing(left, right)?.let { return it }
        val l = left.elementType
        val r = right.elementType
        val wrapped = isListWrapped()
        return when {
            l == AsnTypes.LBRACE && r == AsnTypes.RBRACE -> joined(options.spaceInEmptyBraces)
            l == AsnTypes.LBRACE || r == AsnTypes.RBRACE -> if (wrapped) lineBreak() else joined(options.spaceWithinBraces)
            r == AsnTypes.COMMA -> joined(options.spaceBeforeComma)
            l == AsnTypes.COMMA -> if (wrapped) lineBreak() else joined(options.spaceAfterComma)
            myNode.elementType == AsnTypes.SYNTAX_LIST -> syntaxItemSpacing(left, right, wrapped)
            myNode.elementType == AsnTypes.OBJECT_BODY -> objectItemSpacing(left, right, wrapped)
            myNode.elementType == AsnTypes.OBJECT_SET_BODY -> objectSetItemSpacing(left, right, wrapped)
            else -> if (wrapped) lineBreak() else joined(true)
        }
    }

    /**
     * The whitespace between two items of a `WITH SYNTAX` list: the words in front of a field stay in the line of the
     * field, a phrase (ended by a field, an optional group or a comma) starts a line if the list is wrapped.
     */
    private fun syntaxItemSpacing(left: ASTNode, right: ASTNode, wrapped: Boolean): Spacing = when {
        isCommaWord(right) -> joined(options.spaceBeforeComma)
        isCommaWord(left) -> if (wrapped) lineBreak() else joined(options.spaceAfterComma)
        !endsPhrase(left) -> joined(true)
        wrapped -> lineBreak()
        right.elementType == AsnTypes.SYNTAX_GROUP -> joined(options.spaceBeforeBrackets)
        else -> joined(true)
    }

    /**
     * The whitespace between two items of the body of an object: a phrase starts a line if the body is wrapped, the parts
     * of a phrase stay in one line (a wrap of the phrase, if it is set, is made by the formatter, not by the spacing),
     * a comma sticks to the phrase in front of it.
     */
    private fun objectItemSpacing(left: ASTNode, right: ASTNode, wrapped: Boolean): Spacing = when {
        isCommaWord(right) -> joined(options.spaceBeforeComma)
        isCommaWord(left) -> if (wrapped) lineBreak() else joined(options.spaceAfterComma)
        wrapped && right in objectPhraseStarts(myNode) -> lineBreak()
        else -> partSpacing(left, right)
    }

    /**
     * The whitespace between two items of the body of an object set: an operator sticks to the element in front of it and
     * ends its line if the body is wrapped, so the next element starts a line; the signs `|` and `^` have the space of the
     * set operators of a constraint, the words (`UNION`, `INTERSECTION`, `EXCEPT`, `ALL`) always one blank.
     */
    private fun objectSetItemSpacing(left: ASTNode, right: ASTNode, wrapped: Boolean): Spacing {
        fun spaceAround(operator: ASTNode) =
            if (firstLeaf(operator).elementType in SET_OPERATORS) options.spaceAroundSetOperators else true
        return when {
            right.elementType == AsnTypes.OBJECT_SET_OPERATOR -> joined(spaceAround(right))
            left.elementType == AsnTypes.OBJECT_SET_OPERATOR -> if (wrapped) lineBreak() else joined(spaceAround(left))
            else -> joined(true)
        }
    }

    /**
     * The whitespace inside a group in parentheses of an object set: the space within the parentheses of the code style,
     * one blank between the items; a group is never wrapped.
     */
    private fun setGroupSpacing(left: ASTNode, right: ASTNode): Spacing? {
        if (isError(left) || isError(right)) {
            return bracketAndAssignSpacing(left, right)
        }
        commentSpacing(left, right)?.let { return it }
        val l = left.elementType
        val r = right.elementType
        return when {
            l == AsnTypes.LPAREN && r == AsnTypes.RPAREN -> joined(options.spaceInEmptyParentheses)
            l == AsnTypes.LPAREN || r == AsnTypes.RPAREN -> joined(options.spaceWithinParentheses)
            else -> objectSetItemSpacing(left, right, false)
        }
    }

    /**
     * One space between two parts of a phrase (none behind an ampersand), or the space set in front of an opening brace
     * or parenthesis; never a line break, a line break in the text is removed.
     */
    private fun partSpacing(left: ASTNode, right: ASTNode): Spacing {
        val spaces = if (left.elementType == AsnTypes.AMPERSAND) 0 else spacesBeforeOpening(left, right) ?: 1
        return Spacing.createSpacing(spaces, spaces, 0, false, 0)
    }

    /**
     * The whitespace inside a setting of the raw notation of an object (`&code 1`): no space behind the ampersand, one
     * space (or the one in front of an opening brace) in front of the value, never a line break kept; a part that is in
     * error is not touched.
     */
    private fun settingSpacing(left: ASTNode, right: ASTNode): Spacing? {
        if (isError(left) || isError(right)) {
            return bracketAndAssignSpacing(left, right)
        }
        return commentSpacing(left, right) ?: partSpacing(left, right)
    }

    /**
     * The layout of one phrase of an object with [parts] parts, as chosen in the settings of [group] (the notation the
     * body is written in): a phrase of one part is never wrapped.
     */
    private fun phraseKind(parts: Int, group: AsnListGroup): PhraseKind {
        if (parts < 2) {
            return PhraseKind.ONE_LINE
        }
        val option = options.objectPhraseWrap(group)
        return when (option.wrap) {
            AsnListWrap.SINGLE_LINE -> PhraseKind.ONE_LINE
            AsnListWrap.WRAP_IF_LONG -> PhraseKind.IF_LONG
            AsnListWrap.ALWAYS_WRAPPED -> PhraseKind.WRAPPED
            AsnListWrap.WRAP_ABOVE_COUNT -> if (parts > option.count) PhraseKind.WRAPPED else PhraseKind.ONE_LINE
        }
    }

    /**
     * The items of the body [list] of an object that start a phrase. In the raw notation every item does. In the
     * notation of `WITH SYNTAX` it is the first item and the word the class's syntax list starts a field with; a body
     * without a class, a nested body and an incomplete tree have only the first item, so they are never wrapped inside.
     * Calculated once per body.
     */
    private fun objectPhraseStarts(list: ASTNode): Set<ASTNode> = options.objectPhraseCache.getOrPut(list) {
        val items = generateSequence(list.firstChildNode) { it.treeNext }.filter { isElement(it) && !isCommaWord(it) }.toList()
        val starts = HashSet<ASTNode>()
        if (items.isNotEmpty()) {
            starts += items.first()
            if (isRawBody(list)) {
                starts += items
            } else {
                val owner = list.treeParent
                if (owner != null && owner.elementType == AsnTypes.OBJECT_ASSIGNMENT) {
                    val itemSet = items.toHashSet()
                    AsnObjectSupport.layoutOf(owner.psi).entries.mapNotNull { it.name.node }.filterTo(starts) { it in itemSet }
                }
            }
        }
        starts
    }

    /**
     * The number of parts of the phrase that starts with [first]: the items up to the next start of a phrase, or the name
     * and the value of a setting of the raw notation.
     */
    private fun partCount(first: ASTNode, starts: Set<ASTNode>): Int {
        if (first.elementType == AsnTypes.OBJECT_FIELD_SETTING) {
            return settingPartCount(first)
        }
        var count = 1
        var next = first.treeNext
        while (next != null && next !in starts) {
            if (isElement(next) && !isCommaWord(next)) {
                count++
            }
            next = next.treeNext
        }
        return count
    }

    /**
     * The number of parts of a setting of the raw notation: its name (the ampersand and the field) and its value, if it has
     * one.
     */
    private fun settingPartCount(setting: ASTNode): Int = 1 + generateSequence(setting.firstChildNode) { it.treeNext }.count { isValuePart(it) }

    /**
     * Whether [node] is the value (or type) of a setting of the raw notation: not its ampersand or field, not a comment and
     * not a part that is in error.
     */
    private fun isValuePart(node: ASTNode): Boolean =
        !isIgnored(node) && node.elementType !in SETTING_NAME_PARTS && !isComment(node) && node.elementType != TokenType.ERROR_ELEMENT

    /**
     * The whitespace inside an optional group `[ ... ]` of a `WITH SYNTAX` list: the space within the brackets, within
     * empty brackets and in front of a nested group as set, around a comma as set and one space otherwise; a line break
     * stays as it is.
     */
    private fun syntaxGroupSpacing(left: ASTNode, right: ASTNode): Spacing? {
        if (isError(left) || isError(right)) {
            return bracketAndAssignSpacing(left, right)
        }
        commentSpacing(left, right)?.let { return it }
        val l = left.elementType
        val r = right.elementType
        val space = when {
            l == AsnTypes.LBRACKET && r == AsnTypes.RBRACKET -> options.spaceInEmptyBrackets
            l == AsnTypes.LBRACKET || r == AsnTypes.RBRACKET -> options.spaceWithinBrackets
            isCommaWord(right) -> options.spaceBeforeComma
            isCommaWord(left) -> options.spaceAfterComma
            r == AsnTypes.SYNTAX_GROUP -> options.spaceBeforeBrackets
            else -> true
        }
        return keepLineBreaks(if (space) 1 else 0)
    }

    private fun isError(node: ASTNode): Boolean = node.elementType == TokenType.ERROR_ELEMENT

    // ---------------------------------------------------------------------------------------------------------
    // Columns
    // ---------------------------------------------------------------------------------------------------------

    /**
     * The alignments of the columns of this list, empty at first and extended on demand: only if the list has a group
     * that is aligned in columns, has elements and is wrapped (for sure, or only if it is too long). `null` for every
     * other node and layout.
     */
    private fun createListColumns(): MutableList<Alignment>? {
        val group = groupOf(myNode) ?: return null
        if (!options.alignInColumns(group) || !mayBeWrapped(myNode)) {
            return null
        }
        return ArrayList()
    }

    /**
     * The alignment of column [index] in [list], created if the list has no such column yet. A part that stands behind a
     * wider part of an earlier row may be moved to the right by the alignment (the first argument), so all rows end in the
     * same columns.
     */
    private fun columnAlignment(list: MutableList<Alignment>, index: Int): Alignment {
        while (list.size <= index) {
            list += Alignment.createAlignment(true)
        }
        return list[index]
    }

    /**
     * The alignment of [child], a part of an element of a list that is aligned in columns, in the column of its role: 0
     * for the name (which starts the line and is not aligned), 1 for the type, the value or the constraint, 2 and on for
     * the modifiers, one column each. A part of a row that is missing leaves its column empty. `null` for a comment, a
     * part that is in error, the name, a part behind a comment and everything behind a part that is wrapped.
     */
    private fun elementCellAlignment(list: MutableList<Alignment>, child: ASTNode, row: Row, afterComment: Boolean): Alignment? {
        val type = child.elementType
        if (isComment(child) || isError(child)) {
            return null
        }
        val column = when {
            !row.bodySeen && row.modifiers == 0 && type in NAME_PARTS -> 0
            !row.bodySeen && type in BODY_PARTS -> {
                row.bodySeen = true
                1
            }

            // A row without a type (`&Argument OPTIONAL`) puts its first modifier into the column of the types, so its
            // name counts for the width of the names like the name of every other row.
            !row.bodySeen && row.modifiers == 0 -> {
                row.bodySeen = true
                1
            }

            else -> 2 + row.modifiers++
        }
        return cellAlignment(list, column, child, row, afterComment)
    }

    /**
     * The alignment of [child], an item of a `WITH SYNTAX` list: the words of a phrase are the columns, the first word of
     * a phrase starts the line and is not aligned. `null` for a comment, a comma, a part that is in error and everything
     * the rules of [cellAlignment] exclude.
     */
    private fun phraseCellAlignment(list: MutableList<Alignment>, child: ASTNode, row: Row, afterComment: Boolean): Alignment? {
        if (!isElement(child) || isCommaWord(child)) {
            return null
        }
        return cellAlignment(list, row.words++, child, row, afterComment)
    }

    /**
     * The alignment of the cell [child] in column [column] of its row: none for the first column, behind a comment and
     * behind a part of the row that is wrapped. Remembers whether [child] is wrapped itself.
     */
    private fun cellAlignment(list: MutableList<Alignment>, column: Int, child: ASTNode, row: Row, afterComment: Boolean): Alignment? {
        // A part that stands in several lines is not moved: its inner lines would be indented from the moved start.
        val spans = spansLines(child)
        val aligned = column >= 1 && !row.broken && !afterComment && !spans
        if (spans) {
            row.broken = true
        }
        return if (aligned) columnAlignment(list, column) else null
    }

    /**
     * Whether [node] stands in more than one line after formatting: it has a list that may be wrapped. A line break in the
     * text does not count, the formatter removes it (e.g. inside a tag) or leaves the lines of plain text where they are.
     */
    private fun spansLines(node: ASTNode): Boolean {
        if (mayBeWrapped(node)) {
            return true
        }
        var child = node.firstChildNode
        while (child != null) {
            if (spansLines(child)) {
                return true
            }
            child = child.treeNext
        }
        return false
    }

    /**
     * The whitespace in front of [right], a part aligned in a column: at least the space the settings ask for, at most as
     * many as the column needs. Inside a `WITH SYNTAX` list a line break is not kept, like there.
     */
    private fun columnSpacing(left: ASTNode, right: ASTNode): Spacing {
        val minSpaces = when {
            right.elementType == AsnTypes.SYNTAX_GROUP -> if (options.spaceBeforeBrackets) 1 else 0
            else -> spacesBeforeOpening(left, right) ?: 1
        }
        val keepLineBreaks = myNode.elementType != AsnTypes.SYNTAX_LIST && myNode.elementType != AsnTypes.OBJECT_BODY &&
            myNode.elementType != AsnTypes.OBJECT_FIELD_SETTING
        return Spacing.createSpacing(minSpaces, minSpaces, 0, keepLineBreaks, if (keepLineBreaks) options.keepBlankLines else 0)
    }

    // ---------------------------------------------------------------------------------------------------------
    // Spacing
    // ---------------------------------------------------------------------------------------------------------

    private fun oneSpace(): Spacing = Spacing.createSpacing(1, 1, 0, false, 0)

    private fun noSpace(): Spacing = Spacing.createSpacing(0, 0, 0, false, 0)

    private fun joined(space: Boolean): Spacing = if (space) oneSpace() else noSpace()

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
        val leaf = firstLeaf(node)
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

    private fun firstLeaf(node: ASTNode): ASTNode {
        var leaf: ASTNode = node
        while (true) {
            leaf = firstChild(leaf) ?: break
        }
        return leaf
    }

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
     * What is laid out in text that is not parsed (outside of a value assignment): comments, the space next to braces and
     * parentheses and the space around `::=`.
     */
    private fun bracketAndAssignSpacing(left: ASTNode, right: ASTNode): Spacing? =
        commentSpacing(left, right) ?: bracketSpacing(left, right) ?: assignSpacing(left, right)

    /**
     * The space around the operators, the comma and the colon, `null` if [left] and [right] are none of them. A minus
     * sign is followed by no space at all, the other spaces are set by the settings; a line break stays as it is.
     */
    private fun operatorSpacing(left: ASTNode, right: ASTNode): Spacing? {
        val l = left.elementType
        val r = right.elementType
        if (l == AsnTypes.MINUS || l == AsnTypes.AT_SIGN || r == AsnTypes.AT_SIGN) {
            return noSpace()
        }
        val space = when {
            r == AsnTypes.COMMA -> options.spaceBeforeComma
            l == AsnTypes.COMMA -> options.spaceAfterComma
            r == AsnTypes.COLON -> options.spaceBeforeColon
            l == AsnTypes.COLON -> options.spaceAfterColon
            r == AsnTypes.DOT || l == AsnTypes.DOT -> options.spaceAroundDot
            l in SET_OPERATORS || r in SET_OPERATORS -> options.spaceAroundSetOperators
            l == AsnTypes.EXCLAMATION || firstLeaf(right).elementType == AsnTypes.EXCLAMATION -> options.spaceAroundExceptionMark
            myNode.elementType == AsnTypes.VALUE_RANGE -> return rangeSpacing(l, r)
            else -> return null
        }
        return keepLineBreaks(if (space) 1 else 0)
    }

    /**
     * The space inside a range (`1..10`, `1<..<10`): around the `..` together with the `<` marks of an open bound as the
     * setting says, nothing between a `<` and the `..`; `null` if neither is part of the range operator.
     */
    private fun rangeSpacing(l: IElementType, r: IElementType): Spacing? {
        val leftIsMark = l == AsnTypes.RANGE || l == AsnTypes.LESS
        val rightIsMark = r == AsnTypes.RANGE || r == AsnTypes.LESS
        return when {
            leftIsMark && rightIsMark -> noSpace()
            leftIsMark || rightIsMark -> keepLineBreaks(if (options.spaceAroundRange) 1 else 0)
            else -> null
        }
    }

    /**
     * What is laid out inside a value assignment: comments, the space next to braces and parentheses, the space around
     * `::=`, the operators, the comma and the colon and, for everything else, exactly one space (a line break stays as it
     * is). A part of the tree that is in error is not touched.
     */
    private fun contentSpacing(left: ASTNode, right: ASTNode): Spacing? {
        if (isError(left) || isError(right)) {
            return bracketAndAssignSpacing(left, right)
        }
        // The name of a class field or of a field in a `WITH SYNTAX` list sticks to its ampersand.
        if (left.elementType == AsnTypes.AMPERSAND && myNode.elementType in AMPERSAND_OWNERS) {
            return noSpace()
        }
        return bracketAndAssignSpacing(left, right) ?: operatorSpacing(left, right) ?: keepLineBreaks(1)
    }

    /**
     * The space inside a tag, which always stands in one line: none behind `[`, in front of `]` and behind the minus
     * sign of a number, one between the class and the number, in front of the mode and around a block comment. Only a
     * line comment is followed by a line break, since nothing can be joined to it.
     */
    private fun tagSpacing(left: ASTNode, right: ASTNode): Spacing = when {
        left.elementType == AsnTypes.LINE_COMMENT -> lineBreak()
        isComment(left) || isComment(right) -> oneSpace()
        left.elementType == AsnTypes.LBRACKET || right.elementType == AsnTypes.RBRACKET -> noSpace()
        left.elementType == AsnTypes.MINUS -> noSpace()
        else -> oneSpace()
    }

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
     * Inside the module body: every value assignment and type assignment starts a line, with blank lines around a
     * structure. Other text, e.g. what is not parsed yet, keeps its line breaks, only the space around `::=` and next to
     * braces and parentheses is set.
     */
    private fun bodySpacing(left: ASTNode, right: ASTNode): Spacing? = structureSpacing(left, right) ?: when {
        isAssignment(right) && left.elementType != AsnTypes.BLOCK_COMMENT -> lineBreak()
        else -> bracketAndAssignSpacing(left, right)
    }

    /**
     * The blank lines between the assignment (value or type assignment) that ends in [left] (the assignment itself, or a
     * line comment behind it in its line) and the one that starts with [right] (the assignment itself, or a comment in a
     * line of its own in front of it), if one of them has a type with a list (a structure): the greater of the two
     * numbers set, so the blank lines of the two are never added. `null` if [left] and [right] are no such border or if
     * no number is set.
     */
    private fun structureSpacing(left: ASTNode, right: ASTNode): Spacing? {
        val startsAssignment = isAssignment(right) || (isComment(right) && hasLineBreakBefore(right))
        if (!startsAssignment) {
            return null
        }
        val previous = when {
            isAssignment(left) -> left
            left.elementType == AsnTypes.LINE_COMMENT && !hasLineBreakBefore(left) -> assignmentAt(left.treePrev, true)
            else -> null
        } ?: return null
        val next = assignmentAt(right, false) ?: return null
        val count = maxOf(blankLinesAround(previous), blankLinesAround(next))
        return if (count > 0) blankLines(count) else null
    }

    /**
     * The assignment (value or type assignment) at [start], looking over whitespace and comments, backwards or forwards;
     * `null` if something else comes first.
     */
    private fun assignmentAt(start: ASTNode?, backwards: Boolean): ASTNode? {
        var current = start
        while (current != null) {
            when {
                isAssignment(current) -> return current
                current.elementType == TokenType.WHITE_SPACE || isComment(current) ->
                    current = if (backwards) current.treePrev else current.treeNext

                else -> return null
            }
        }
        return null
    }

    /**
     * The number of blank lines set for [assignment]: the one of the first list in its type (`SEQUENCE { ... }`,
     * `ENUMERATED { ... }`, `BIT STRING { ... }`), 0 if the type has none.
     */
    private fun blankLinesAround(assignment: ASTNode): Int {
        val group = typeListGroup(assignment) ?: return 0
        return options.typeBlankLines[group] ?: 0
    }

    /**
     * Whether [node] is a value assignment, a type assignment, a class assignment or an object assignment.
     */
    private fun isAssignment(node: ASTNode): Boolean =
        node.elementType == AsnTypes.VALUE_ASSIGNMENT || node.elementType == AsnTypes.TYPE_ASSIGNMENT ||
            node.elementType == AsnTypes.CLASS_ASSIGNMENT || node.elementType == AsnTypes.OBJECT_ASSIGNMENT ||
            node.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT

    /**
     * The group of the first list of the type in [assignment]: in a value assignment the type stands in front of the `::=`
     * and the value behind it, so only what is in front of it is looked at; the type of a type assignment stands behind it.
     */
    private fun typeListGroup(assignment: ASTNode): AsnListGroup? {
        var found: AsnListGroup? = null
        var ended = false
        val typeInFrontOfAssign = assignment.elementType == AsnTypes.VALUE_ASSIGNMENT

        fun visit(node: ASTNode) {
            var child = node.firstChildNode
            while (child != null && found == null && !ended) {
                val type = child.elementType
                val group = TYPE_LISTS[type]
                when {
                    type == AsnTypes.ASSIGN && typeInFrontOfAssign -> ended = true
                    group != null -> found = group
                    else -> visit(child)
                }
                child = child.treeNext
            }
        }

        visit(assignment)
        return found
    }

    /**
     * How one phrase of the body of an object is laid out: in one line, wrapped only if it does not fit, or wrapped.
     */
    private enum class PhraseKind { ONE_LINE, IF_LONG, WRAPPED }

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
         * The nodes that are the list of a type, each with the group of its settings.
         */
        val TYPE_LISTS: Map<IElementType, AsnListGroup> by lazy {
            LIST_GROUPS.filterValues { it.section == AsnListSection.TYPES }
        }

        /**
         * The nodes that are a list between braces, each with the group of its settings. The body of an object is in the
         * map only to be a list: its group depends on its notation and is found by [groupOf], not here.
         */
        val LIST_GROUPS: Map<IElementType, AsnListGroup> = mapOf(
            AsnTypes.COMPONENT_TYPE_LIST to AsnListGroup.STRUCTURE_TYPE,
            AsnTypes.ENUMERATION_ITEM_LIST to AsnListGroup.ENUMERATED_TYPE,
            AsnTypes.NAMED_BIT_LIST to AsnListGroup.BIT_STRING_TYPE,
            AsnTypes.NAMED_VALUE_LIST to AsnListGroup.STRUCTURE_VALUE,
            AsnTypes.VALUE_LIST to AsnListGroup.STRUCTURE_VALUE,
            AsnTypes.NAMED_BIT_VALUE_LIST to AsnListGroup.BIT_STRING_VALUE,
            AsnTypes.OBJECT_IDENTIFIER_VALUE to AsnListGroup.OID_VALUE,
            AsnTypes.MULTIPLE_TYPE_CONSTRAINTS to AsnListGroup.WITH_COMPONENTS,
            AsnTypes.CLASS_FIELD_LIST to AsnListGroup.CLASS_TYPE,
            AsnTypes.SYNTAX_LIST to AsnListGroup.WITH_SYNTAX,
            AsnTypes.OBJECT_BODY to AsnListGroup.OBJECT_SYNTAX,
            AsnTypes.OBJECT_SET_BODY to AsnListGroup.OBJECT_SET,
        )

        /**
         * The items of the body of an object set that are operands of its element sets: they are counted as elements.
         */
        val SET_OPERANDS = setOf(AsnTypes.OBJECT_SET_ELEMENT_REF, AsnTypes.OBJECT_SET_GROUP, AsnTypes.OBJECT_BODY)

        /**
         * The elements of a list that have several parts, which a list aligned in columns puts into columns: a component, a
         * named value, a field of a class and an element of `WITH COMPONENTS`.
         */
        val TABLE_ELEMENTS = setOf(
            AsnTypes.COMPONENT_TYPE, AsnTypes.NAMED_VALUE, AsnTypes.CLASS_FIELD, AsnTypes.NAMED_CONSTRAINT, AsnTypes.OBJECT_FIELD_SETTING,
        )

        /**
         * The parts of an element of a table that make its name (column 0): the ampersand and the word of a class field,
         * the name of a component, of a named value and of an element of `WITH COMPONENTS`.
         */
        val NAME_PARTS = setOf(
            AsnTypes.AMPERSAND, AsnTypes.IDENTIFIER, AsnTypes.UPPER_REFERENCE, AsnTypes.NAMED_VALUE_REF, AsnTypes.CONSTRAINT_COMPONENT_REF,
            AsnTypes.OBJECT_FIELD_REF,
        )

        /**
         * The parts of a setting of the raw notation of an object that make its name: the ampersand and the field.
         */
        val SETTING_NAME_PARTS = setOf(AsnTypes.AMPERSAND, AsnTypes.OBJECT_FIELD_REF)

        /**
         * The parts of an element of a table behind the name (column 1): the type of a component or of a class field, the
         * value of a named value and the constraint of an element of `WITH COMPONENTS`.
         */
        val BODY_PARTS = setOf(AsnTypes.TYPE_NOTATION, AsnTypes.VALUE_NOTATION, AsnTypes.CONSTRAINT, AsnTypes.OBJECT_BODY)

        /**
         * The nodes whose name sticks to an ampersand in front of it.
         */
        val AMPERSAND_OWNERS = setOf(
            AsnTypes.CLASS_FIELD, AsnTypes.SYNTAX_FIELD_REF, AsnTypes.OBJECT_FIELD_SETTING, AsnTypes.OBJECT_CLASS_FIELD_REF,
        )

        /**
         * The tokens of a list that are no elements.
         */
        val LIST_PUNCTUATION = setOf(AsnTypes.LBRACE, AsnTypes.RBRACE, AsnTypes.COMMA)

        /**
         * The operators of a constraint that have one setting for the space around them.
         */
        val SET_OPERATORS = setOf(AsnTypes.PIPE, AsnTypes.CARET)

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
