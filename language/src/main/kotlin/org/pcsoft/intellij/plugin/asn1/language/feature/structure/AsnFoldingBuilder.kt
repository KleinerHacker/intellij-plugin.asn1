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

import com.intellij.application.options.CodeStyle
import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassFieldList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraint
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumerationItemList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleDefinition
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitValueList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedValueList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectBody
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectIdentifierValue
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetBody
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnSyntaxGroup
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnSyntaxList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueList

/**
 * Code folding of ASN.1 files. The regions are:
 *
 * * A module folds from `BEGIN` to `END`, both words included, shown as `...`. A module without `BEGIN` or without
 *   `END` (while it is typed) has no region.
 * * A structure folds between its braces, which stay visible (`{...}`). Structures are the component lists of the
 *   types `SEQUENCE`, `SET` and `CHOICE`, and the braced values behind `::=` and inside of other values: the named
 *   value list of a `SEQUENCE`/`SET` and the list of a `SEQUENCE OF`/`SET OF`. Nested structures fold on their own.
 * * An information object class folds like a structure: the field list of `CLASS` and the list of `WITH SYNTAX`
 *   between their braces, and every optional group of the `WITH SYNTAX` list between its square brackets (`[...]`).
 *   Nested groups fold on their own.
 * * The body of an information object folds between its braces over several lines and shows its content in one line, as
 *   the formatter writes it if a phrase is forced into one line: `{ CODE 1 ARGUMENT BOOLEAN }`. If that line does not
 *   fit before the right margin of the code style, the placeholder ends with an ellipsis behind the last word that
 *   still fits: `{ CODE 1 ARGUMENT...}`; a body nested in it folds on its own. It is expanded by default.
 * * A body written in the raw notation (`{ &code 1, &Argument INTEGER }`) is shown as if it was written in the notation of
 *   the `WITH SYNTAX` list of its class (`{ CODE 1 ARGUMENT INTEGER }`), cut the same way; a class without such a list
 *   shows only `{...}`. A body in the notation of `WITH SYNTAX` is shown as it is.
 * * The body of an information object set folds exactly like the body of an object: `{ read | write }`, cut behind the
 *   last word that fits (`{ read |...}`), only the ellipsis if not even the first word fits, expanded by default.
 * * A short list folds between its braces as well, but keeps its content, like a one-line method in Java:
 *   `{ iso(1) member-body(2) 113549 }`. This applies to object identifier values, named bit values, the named bit
 *   list of a `BIT STRING` and the enumeration item list of an `ENUMERATED`. The content is shown in one line,
 *   without comments.
 * * A constraint folds between its parentheses, which stay visible (`(...)`), also if it stands in one line. Only
 *   the outermost constraint folds; the constraints inside of it are part of its region.
 * * A documentation comment over several lines folds as a whole, shown as `/**...*/` (the star and slash included). It
 *   is expanded by default. A comment which is not closed and every other comment has no region.
 *
 * Modules, structures and constraints with their braces or parentheses in one line have to span several lines to
 * have a region, except the constraints, which always have one. Modules and structures are expanded by default. A
 * list with content is collapsed by default, unless the line would become longer than the right margin of the code
 * style then. A constraint is always collapsed by default.
 *
 * The builder works on incomplete or invalid text: a missing token simply means there is no region.
 */
class AsnFoldingBuilder : FoldingBuilderEx(), DumbAware {
    /**
     * Every descriptor carries its placeholder and its default state itself, so the platform needs no further
     * question to this builder (which is combined with the builders of other features of the language).
     */
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val descriptors = mutableListOf<FoldingDescriptor>()
        for (comment in PsiTreeUtil.findChildrenOfType(root, AsnBlockComment::class.java)) {
            if (isFoldableDocComment(comment.text)) {
                descriptors += descriptor(comment.node, comment.textRange, DOC_PLACEHOLDER, false)
            }
        }
        for (module in PsiTreeUtil.findChildrenOfType(root, AsnModuleDefinition::class.java)) {
            moduleRange(module)?.let { descriptors += descriptor(module.node, it, PLACEHOLDER, false) }
        }
        for (structure in structuresOf(root)) {
            braceRange(structure.node, document)?.let { descriptors += descriptor(structure.node, it, PLACEHOLDER, false) }
        }
        val objectMargin = rightMarginOf(root)
        val bodies = PsiTreeUtil.findChildrenOfType(root, AsnObjectBody::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnObjectSetBody::class.java)
        for (body in bodies) {
            braceRange(body.node, document)
                ?.let { descriptors += descriptor(body.node, it, objectPlaceholder(body.node, document, objectMargin), false) }
        }
        for (group in PsiTreeUtil.findChildrenOfType(root, AsnSyntaxGroup::class.java)) {
            braceRange(group.node, document, AsnTypes.LBRACKET, AsnTypes.RBRACKET)
                ?.let { descriptors += descriptor(group.node, it, PLACEHOLDER, false) }
        }
        val margin = rightMarginOf(root)
        for (list in contentListsOf(root)) {
            val range = braceRange(list.node, document) ?: continue
            val collapsed = fitsIntoMargin(list.node, document, margin)
            descriptors += descriptor(list.node, range, contentPlaceholder(list.node), collapsed)
        }
        for (constraint in constraintsOf(root)) {
            parenthesesRange(constraint.node, document)?.let { descriptors += descriptor(constraint.node, it, PLACEHOLDER, true) }
        }
        return descriptors.toTypedArray()
    }

    override fun getPlaceholderText(node: ASTNode): String {
        if (node.psi is AsnBlockComment) return DOC_PLACEHOLDER
        if (node.psi is AsnObjectBody || node.psi is AsnObjectSetBody) {
            val file = node.psi.containingFile ?: return PLACEHOLDER
            val document = file.viewProvider.document ?: return PLACEHOLDER
            return objectPlaceholder(node, document, rightMarginOf(file))
        }
        return if (isContentList(node.psi)) contentPlaceholder(node) else PLACEHOLDER
    }

    override fun isCollapsedByDefault(node: ASTNode): Boolean {
        if (node.psi is AsnConstraint) return true
        if (!isContentList(node.psi)) return false
        val file = node.psi.containingFile ?: return false
        val document = file.viewProvider.document ?: return false
        return fitsIntoMargin(node, document, rightMarginOf(file))
    }

    /** `true` if [text] is a closed documentation comment over several lines. */
    private fun isFoldableDocComment(text: String): Boolean =
        AsnDocCommentSupport.isDocComment(text) && text.endsWith("*/") && '\n' in text

    private fun descriptor(node: ASTNode, range: TextRange, placeholder: String, collapsed: Boolean) =
        FoldingDescriptor(node, range, null, placeholder, collapsed, emptySet<Any>())

    /** The right margin of the code style of the file holding [element], 0 if it has none. */
    private fun rightMarginOf(element: PsiElement): Int =
        element.containingFile?.let { CodeStyle.getSettings(it).getRightMargin(AsnLanguage) } ?: 0

    /** `true` if the [list] folded needs no more than [margin] characters in its line, always if there is no margin. */
    private fun fitsIntoMargin(list: ASTNode, document: Document, margin: Int): Boolean {
        if (margin <= 0) return true
        val length = foldedLineLength(list, document) ?: return false
        return length <= margin
    }

    /** All structures below [root]: component lists of types, braced lists of values and the lists of a class. */
    private fun structuresOf(root: PsiElement): List<PsiElement> =
        PsiTreeUtil.findChildrenOfType(root, AsnComponentTypeList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnNamedValueList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnValueList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnClassFieldList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnSyntaxList::class.java)

    /**
     * All lists below [root] which keep their content when folded: object identifier values, named bit values, named
     * bit lists and enumeration item lists.
     */
    private fun contentListsOf(root: PsiElement): List<PsiElement> =
        PsiTreeUtil.findChildrenOfType(root, AsnObjectIdentifierValue::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnNamedBitValueList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnNamedBitList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnEnumerationItemList::class.java)

    /** All outermost constraints below [root], i.e. those which are not part of another constraint. */
    private fun constraintsOf(root: PsiElement): List<PsiElement> =
        PsiTreeUtil.findChildrenOfType(root, AsnConstraint::class.java)
            .filter { PsiTreeUtil.getParentOfType(it, AsnConstraint::class.java) == null }

    private fun isContentList(element: PsiElement): Boolean =
        element is AsnObjectIdentifierValue || element is AsnNamedBitValueList ||
            element is AsnNamedBitList || element is AsnEnumerationItemList

    /** The range from the start of `BEGIN` to the end of `END` of [module], or `null` if one of them is missing. */
    private fun moduleRange(module: AsnModuleDefinition): TextRange? {
        val begin = module.node.findChildByType(AsnTypes.BEGIN) ?: return null
        val end = module.node.findChildByType(AsnTypes.END) ?: return null
        return rangeOrNull(begin.startOffset, end.textRange.endOffset)
    }

    /**
     * The range between the braces of [structure] (or between the brackets [openType] and [closeType] given), or
     * `null` if a brace is missing or both braces stand in the same line.
     */
    private fun braceRange(
        structure: ASTNode,
        document: Document,
        openType: IElementType = AsnTypes.LBRACE,
        closeType: IElementType = AsnTypes.RBRACE,
    ): TextRange? {
        val open = structure.findChildByType(openType) ?: return null
        val close = structure.findChildByType(closeType) ?: return null
        val start = open.textRange.endOffset
        val end = close.startOffset
        if (start > end || end > document.textLength) return null
        if (document.getLineNumber(start) == document.getLineNumber(end)) return null
        return rangeOrNull(start, end)
    }

    /**
     * The range between the parentheses of [constraint], in one line or not, or `null` if a parenthesis is missing
     * (e.g. while the user types) or there is nothing between them.
     */
    private fun parenthesesRange(constraint: ASTNode, document: Document): TextRange? {
        val open = constraint.findChildByType(AsnTypes.LPAREN) ?: return null
        val close = generateSequence(constraint.lastChildNode) { it.treePrev }
            .firstOrNull { it.elementType == AsnTypes.RPAREN } ?: return null
        val start = open.textRange.endOffset
        val end = close.startOffset
        if (start > end || end > document.textLength) return null
        return rangeOrNull(start, end)
    }

    /**
     * The text shown for a folded [list]: its content in one line, framed by one blank each. Whitespace is reduced to
     * a single blank, comments are dropped.
     */
    private fun contentPlaceholder(list: ASTNode): String {
        val open = list.findChildByType(AsnTypes.LBRACE)?.psi ?: return BLANK
        val close = list.findChildByType(AsnTypes.RBRACE)?.psi ?: return BLANK
        val text = StringBuilder()
        var leaf = PsiTreeUtil.nextLeaf(open)
        while (leaf != null && leaf.textRange.startOffset < close.textRange.startOffset) {
            if (leaf is PsiWhiteSpace || leaf is PsiComment) text.append(' ') else text.append(leaf.text)
            leaf = PsiTreeUtil.nextLeaf(leaf)
        }
        val content = text.toString().replace(WHITESPACE_RUN, " ").trim()
        return if (content.isEmpty()) BLANK else " $content "
    }

    /**
     * The text shown for a folded body of an object: its content in one line, framed by one blank each (see
     * [contentPlaceholder]). If the line of the folded body would be longer than [margin], the content is cut behind the
     * last word that still fits together with an ellipsis (`{ CODE 1 ARGUMENT...}`), or is only the ellipsis if not even
     * the first word fits. There is no limit if [margin] is 0.
     */
    private fun objectPlaceholder(body: ASTNode, document: Document, margin: Int): String {
        val owner = body.treeParent?.takeIf { it.elementType == AsnTypes.OBJECT_ASSIGNMENT }?.psi
        val full = if (owner != null && AsnObjectSupport.layoutOf(owner).mode == AsnObjectSupport.Mode.RAW) {
            // The raw notation is shown as the notation of WITH SYNTAX; without such a list there is nothing to show.
            " ${AsnObjectSupport.syntaxTextOf(owner) ?: return PLACEHOLDER} "
        } else {
            contentPlaceholder(body)
        }
        if (margin <= 0) return full
        val budget = foldedLineLength(body, document)?.let { margin - (it - contentPlaceholder(body).length) } ?: return full
        if (full.length <= budget) return full
        val content = full.trim()
        // One blank in front and the ellipsis behind the last word.
        val room = budget - 1 - PLACEHOLDER.length
        var end = minOf(room, content.length)
        while (end > 0 && !(end == content.length || content[end] == ' ')) end--
        val cut = content.substring(0, maxOf(end, 0)).trimEnd()
        return if (cut.isEmpty()) PLACEHOLDER else " $cut$PLACEHOLDER"
    }

    /**
     * The length of the line holding the opening brace of [list] once it is folded, i.e. everything in front of the
     * folded region, the placeholder and everything behind it up to the end of the line of the closing brace. `null`
     * if a brace is missing or does not fit to [document].
     */
    private fun foldedLineLength(list: ASTNode, document: Document): Int? {
        val start = list.findChildByType(AsnTypes.LBRACE)?.textRange?.endOffset ?: return null
        val end = list.findChildByType(AsnTypes.RBRACE)?.startOffset ?: return null
        if (start > end || end > document.textLength) return null
        val before = start - document.getLineStartOffset(document.getLineNumber(start))
        val after = document.getLineEndOffset(document.getLineNumber(end)) - end
        return before + contentPlaceholder(list).length + after
    }

    private fun rangeOrNull(start: Int, end: Int): TextRange? = if (start < end) TextRange(start, end) else null

    private companion object {
        /** The text shown instead of a folded region without content. */
        const val PLACEHOLDER = "..."

        /** The text shown instead of a folded documentation comment. */
        const val DOC_PLACEHOLDER = "/**...*/"

        /** The text shown instead of a folded list without any content. */
        const val BLANK = " "

        val WHITESPACE_RUN = Regex("\\s+")
    }
}
