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

package org.pcsoft.intellij.plugin.asn1.language.feature.inspection

import com.intellij.openapi.editor.Document
import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.IElementType
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTagSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagDefault
import org.pcsoft.intellij.plugin.asn1.language.types.AsnTagMode

/**
 * A replacement of the text in [range] by [text]; an empty range inserts, an empty text deletes.
 *
 * @property range The replaced range of the document.
 * @property text The new text.
 */
data class AsnTextEdit(val range: TextRange, val text: String)

/**
 * Changes the tag default of a module (ITU-T X.680 (07/2002) clause 12.1) and, if wanted, keeps the meaning of the
 * tags of the module:
 *
 * - A tag without `IMPLICIT`/`EXPLICIT` whose mode changes (clause 30.6) gets its previous mode written behind it.
 * - The components of a list that loses its automatic tags (clauses 24.2 and 28.2) get them written as `[0]`, `[1]`,
 *   ..., with `IMPLICIT` where the new tag default does not imply it.
 * - A list without tags that the new tag default `AUTOMATIC TAGS` tags automatically cannot keep its meaning; it is
 *   only reported.
 *
 * Only the parsed value assignments are seen; a type reference is treated as not being a `CHOICE`, like everywhere in
 * [AsnTagSupport]. All edits are worked out on the tree before the change and applied from the end of the document.
 */
object AsnTagDefaultRewriter {
    /**
     * What changing the tag default of [module] to [target] (`null` removes it) changes.
     */
    fun analyze(module: PsiElement, target: AsnTagDefault?): AsnTagDefaultAnalysis {
        val previous = AsnTagSupport.effectiveTagDefaultOf(module)
        val next = AsnTagDefault.effective(target)
        val body = module.node?.findChildByType(AsnTypes.MODULE_BODY)?.psi
        val tags = body?.let { elementsOf(it, AsnTypes.TAG) }.orEmpty()
        val lists = body?.let { elementsOf(it, AsnTypes.COMPONENT_TYPE_LIST) }.orEmpty()
            .filter { hasTypedComponent(it) && !hasTaggedComponent(it) }
        val changing = tags.filter { tag ->
            AsnTagSupport.writtenModeOf(tag) == null && AsnTagEditing.closingBracketOf(tag) != null &&
                AsnTagSupport.impliedModeOf(tag) != impliedModeOf(tag, next)
        }
        val redundant = tags.filter { tag ->
            val written = AsnTagSupport.writtenModeOf(tag)
            written != null && written == impliedModeOf(tag, next) && written != AsnTagSupport.impliedModeOf(tag)
        }
        val automaticBefore = previous == AsnTagDefault.AUTOMATIC
        val automaticAfter = next == AsnTagDefault.AUTOMATIC
        return AsnTagDefaultAnalysis(
            module = module,
            target = target,
            tagsChangingMode = changing,
            listsLosingAutomaticTags = if (automaticBefore && !automaticAfter) lists else emptyList(),
            listsGainingAutomaticTags = if (!automaticBefore && automaticAfter) lists else emptyList(),
            modesBecomingRedundant = redundant,
        )
    }

    /**
     * The edits [choice] needs for the change [analysis] describes, on the unchanged tree: none for
     * [AsnTagDefaultChoice.CANCEL], only the one of the module header for [AsnTagDefaultChoice.DEFAULT_ONLY].
     */
    fun editsOf(analysis: AsnTagDefaultAnalysis, choice: AsnTagDefaultChoice): List<AsnTextEdit> {
        if (choice == AsnTagDefaultChoice.CANCEL) return emptyList()
        val edits = mutableListOf<AsnTextEdit>()
        headerEditOf(analysis.module, analysis.target)?.let(edits::add)
        if (choice == AsnTagDefaultChoice.DEFAULT_ONLY) return edits
        val next = AsnTagDefault.effective(analysis.target)
        for (tag in analysis.tagsChangingMode) {
            val closing = AsnTagEditing.closingBracketOf(tag) ?: continue
            edits += AsnTextEdit(TextRange.from(closing.textRange.endOffset, 0), " ${AsnTagSupport.impliedModeOf(tag).keyword}")
        }
        for (list in analysis.listsLosingAutomaticTags) edits += automaticTagEditsOf(list, next)
        if (choice == AsnTagDefaultChoice.KEEP_MEANING_AND_REMOVE_REDUNDANT) {
            for (tag in analysis.modesBecomingRedundant) {
                val mode = AsnTagSupport.modeTokenOf(tag) ?: continue
                edits += AsnTextEdit(AsnTagEditing.rangeWithLeadingWhitespace(mode), "")
            }
        }
        return edits
    }

    /**
     * The edit of the module header that writes, replaces or (for a `null` [target]) removes the tag default of
     * [module]; a missing one is inserted behind the encoding reference default or behind `DEFINITIONS`. `null` if
     * there is nothing to change or no place for it.
     */
    fun headerEditOf(module: PsiElement, target: AsnTagDefault?): AsnTextEdit? {
        val tagDefault = AsnTagSupport.tagDefaultElementOf(module)
        return when {
            tagDefault != null && target != null -> AsnTextEdit(tagDefault.textRange, target.phrase)
            tagDefault != null -> AsnTextEdit(AsnTagEditing.rangeWithLeadingWhitespace(tagDefault), "")
            target != null -> {
                val anchor = module.node?.findChildByType(AsnTypes.ENCODING_REFERENCE_DEFAULT)?.psi
                    ?: module.node?.findChildByType(AsnTypes.DEFINITIONS)?.psi
                    ?: return null
                AsnTextEdit(TextRange.from(anchor.textRange.endOffset, 0), " ${target.phrase}")
            }

            else -> null
        }
    }

    /**
     * Applies [edits] to [document], from the end, so the offsets of the edits in front stay valid.
     */
    fun applyTo(document: Document, edits: List<AsnTextEdit>) {
        for (edit in edits.sortedByDescending { it.range.startOffset }) {
            document.replaceString(edit.range.startOffset, edit.range.endOffset, edit.text)
        }
    }

    /**
     * [text] with [edits] applied, from the end, so the offsets of the edits in front stay valid.
     */
    fun applyTo(text: String, edits: List<AsnTextEdit>): String {
        val result = StringBuilder(text)
        for (edit in edits.sortedByDescending { it.range.startOffset }) {
            result.replace(edit.range.startOffset, edit.range.endOffset, edit.text)
        }
        return result.toString()
    }

    private fun elementsOf(root: PsiElement, type: IElementType): List<PsiElement> =
        PsiTreeUtil.collectElements(root) { it.node?.elementType == type }.toList()

    private fun impliedModeOf(tag: PsiElement, tagDefault: AsnTagDefault): AsnTagMode =
        tagDefault.impliedMode(AsnTagSupport.isUntaggedChoiceBehind(tag))

    private fun typesOf(list: PsiElement): List<PsiElement?> =
        AsnComponentTypeSupport.componentTypesOf(list).map { AsnTagSupport.typeNotationOfComponent(it) }

    private fun hasTypedComponent(list: PsiElement): Boolean = typesOf(list).any { it != null }

    private fun hasTaggedComponent(list: PsiElement): Boolean =
        typesOf(list).any { type -> type != null && AsnTagSupport.tagsOf(type).isNotEmpty() }

    /**
     * `[n] ` in front of the type of the n-th component of [list], with the mode automatic tagging gives it (implicit,
     * explicit for an untagged `CHOICE`) where [tagDefault] does not imply it.
     */
    private fun automaticTagEditsOf(list: PsiElement, tagDefault: AsnTagDefault): List<AsnTextEdit> =
        typesOf(list).mapIndexedNotNull { index, type ->
            if (type == null) return@mapIndexedNotNull null
            val untaggedChoice = AsnConstraintSupport.builtinTypeOf(type) == AsnBuiltinType.CHOICE
            val automaticMode = if (untaggedChoice) AsnTagMode.EXPLICIT else AsnTagMode.IMPLICIT
            val mode = if (automaticMode == tagDefault.impliedMode(untaggedChoice)) "" else " ${automaticMode.keyword}"
            AsnTextEdit(TextRange.from(type.textRange.startOffset, 0), "[$index]$mode ")
        }
}
