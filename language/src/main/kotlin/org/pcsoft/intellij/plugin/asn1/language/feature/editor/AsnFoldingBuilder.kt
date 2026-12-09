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

import com.intellij.lang.ASTNode
import com.intellij.lang.folding.FoldingBuilderEx
import com.intellij.lang.folding.FoldingDescriptor
import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnModuleDefinition
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedValueList
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnValueList

/**
 * Code folding of ASN.1 files. Two kinds of regions exist, both are expanded by default and shown as `...`:
 *
 * * A module folds from `BEGIN` to `END`, both words included. A module without `BEGIN` or without `END` (while it is
 *   typed) has no region.
 * * A structure folds between its braces, which stay visible (`{...}`). Only a structure spanning several lines has a
 *   region. Structures are the component lists of the types `SEQUENCE`, `SET` and `CHOICE`, and the braced values
 *   behind `::=` and inside of other values: the named value list of a `SEQUENCE`/`SET` and the list of a
 *   `SEQUENCE OF`/`SET OF`. Nested structures fold on their own.
 *
 * The builder works on incomplete or invalid text: a missing token simply means there is no region.
 */
class AsnFoldingBuilder : FoldingBuilderEx(), DumbAware {
    override fun buildFoldRegions(root: PsiElement, document: Document, quick: Boolean): Array<FoldingDescriptor> {
        val descriptors = mutableListOf<FoldingDescriptor>()
        for (module in PsiTreeUtil.findChildrenOfType(root, AsnModuleDefinition::class.java)) {
            moduleRange(module)?.let { descriptors += FoldingDescriptor(module.node, it) }
        }
        for (structure in structuresOf(root)) {
            braceRange(structure, document)?.let { descriptors += FoldingDescriptor(structure.node, it) }
        }
        return descriptors.toTypedArray()
    }

    override fun getPlaceholderText(node: ASTNode): String = PLACEHOLDER

    override fun isCollapsedByDefault(node: ASTNode): Boolean = false

    /** All structures below [root]: component lists of types and braced lists of values. */
    private fun structuresOf(root: PsiElement): List<PsiElement> =
        PsiTreeUtil.findChildrenOfType(root, AsnComponentTypeList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnNamedValueList::class.java) +
            PsiTreeUtil.findChildrenOfType(root, AsnValueList::class.java)

    /** The range from the start of `BEGIN` to the end of `END` of [module], or `null` if one of them is missing. */
    private fun moduleRange(module: AsnModuleDefinition): TextRange? {
        val begin = module.node.findChildByType(AsnTypes.BEGIN) ?: return null
        val end = module.node.findChildByType(AsnTypes.END) ?: return null
        return rangeOrNull(begin.startOffset, end.textRange.endOffset)
    }

    /**
     * The range between the braces of [structure], or `null` if a brace is missing or both braces stand in the same
     * line.
     */
    private fun braceRange(structure: PsiElement, document: Document): TextRange? {
        val open = structure.node.findChildByType(AsnTypes.LBRACE) ?: return null
        val close = structure.node.findChildByType(AsnTypes.RBRACE) ?: return null
        val start = open.textRange.endOffset
        val end = close.startOffset
        if (start > end || end > document.textLength) return null
        if (document.getLineNumber(start) == document.getLineNumber(end)) return null
        return rangeOrNull(start, end)
    }

    private fun rangeOrNull(start: Int, end: Int): TextRange? = if (start < end) TextRange(start, end) else null

    private companion object {
        /** The text shown instead of a folded region. */
        const val PLACEHOLDER = "..."
    }
}
