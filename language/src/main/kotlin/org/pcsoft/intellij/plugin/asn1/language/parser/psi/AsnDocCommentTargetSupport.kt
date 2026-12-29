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

import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTagPlace

/**
 * Finds what the tags of a documentation comment may refer to. Works on incomplete trees: what is not there simply
 * yields nothing.
 */
object AsnDocCommentTargetSupport {
    private val ASSIGNMENTS = TokenSet.create(
        AsnTypes.TYPE_ASSIGNMENT,
        AsnTypes.VALUE_ASSIGNMENT,
        AsnTypes.CLASS_ASSIGNMENT,
        AsnTypes.OBJECT_ASSIGNMENT,
        AsnTypes.OBJECT_SET_ASSIGNMENT,
    )

    private val DOCUMENTABLE = TokenSet.orSet(
        ASSIGNMENTS,
        TokenSet.create(AsnTypes.COMPONENT_TYPE, AsnTypes.ENUMERATION_ITEM, AsnTypes.NAMED_BIT, AsnTypes.CLASS_FIELD),
    )

    private val NAME_TOKENS = TokenSet.create(AsnTypes.IDENTIFIER, AsnTypes.UPPER_REFERENCE)

    private val MEMBER_LISTS = TokenSet.create(
        AsnTypes.COMPONENT_TYPE_LIST,
        AsnTypes.ENUMERATION_ITEM_LIST,
        AsnTypes.NAMED_BIT_LIST,
    )

    /** Whether a documentation comment in front of [element] documents it: a definition or a member of one. */
    fun isDocumentable(element: PsiElement): Boolean =
        element.node?.elementType?.let(DOCUMENTABLE::contains) == true

    /**
     * The definition, component, item, named bit or class field that [comment] documents: the one written directly
     * behind it, only whitespace and further comments may stand between. `null` if there is none.
     */
    fun documentedElementOf(comment: PsiElement): PsiElement? {
        var leaf = PsiTreeUtil.nextLeaf(comment)
        while (leaf != null && (leaf is PsiWhiteSpace || leaf is PsiComment || leaf.textLength == 0)) {
            leaf = PsiTreeUtil.nextLeaf(leaf)
        }
        val start = leaf?.textRange?.startOffset ?: return null
        return generateSequence(leaf) { it.parent }
            .takeWhile { it !is PsiFile && it.textRange.startOffset == start }
            .firstOrNull(::isDocumentable)
    }

    /**
     * Whether a tag of use at [place] makes sense in [comment], judged by what the comment documents.
     */
    fun fitsAt(comment: PsiElement, place: AsnDocTagPlace): Boolean {
        if (place == AsnDocTagPlace.ANY) return true
        if (place == AsnDocTagPlace.MEMBERS) return takesMemberTags(comment)
        val documented = documentedElementOf(comment)?.node?.elementType
        return if (place == AsnDocTagPlace.TYPE_DEFINITION) {
            documented == AsnTypes.TYPE_ASSIGNMENT || documented == AsnTypes.CLASS_ASSIGNMENT
        } else {
            ASSIGNMENTS.contains(documented) || (documented == null && moduleBehind(comment) != null)
        }
    }

    /**
     * A class or a type with components, enumeration items, named bits or named numbers, for a `SEQUENCE OF` or
     * `SET OF` the element type; a type which cannot be followed may have them, too.
     */
    private fun takesMemberTags(comment: PsiElement): Boolean {
        val documented = documentedElementOf(comment) ?: return false
        if (documented.node?.elementType == AsnTypes.CLASS_ASSIGNMENT) return true
        val notation = documented.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return false
        val type = memberTypeOf(notation) ?: return true
        return type.node?.getChildren(MEMBER_LISTS)?.isNotEmpty() == true
    }

    /**
     * The type notation whose members the type [notation] has: the end of its reference chain and, for a `SEQUENCE OF`
     * or `SET OF`, the one of its element type, over any number of levels. `null` if it cannot be followed: a reference
     * names nothing or the types refer to each other endlessly.
     */
    private fun memberTypeOf(notation: PsiElement): PsiElement? {
        val visited = HashSet<PsiElement>()
        var current = notation
        while (visited.add(current)) {
            val resolved = AsnTypeResolver.resolve(current)
            if (resolved.status != AsnTypeStatus.RESOLVED) return null
            current = AsnCollectionTypeSupport.elementTypeNotationOf(resolved.target) ?: return resolved.target
        }
        return null
    }

    /**
     * The definitions `@ref` may name at [element], a comment or a declaration, by name: every assignment of the module
     * it is written in or is, or of the module behind it for a comment in front of a module.
     */
    fun definitionsOf(element: PsiElement): List<Pair<String, PsiElement>> {
        val moduleBody = moduleBodyOf(element) ?: return emptyList()
        return moduleBody.children
            .filter { child -> child.node?.elementType?.let(ASSIGNMENTS::contains) == true }
            .mapNotNull(::named)
    }

    /**
     * The names `@field` and `@param` may describe in [comment], by name: the components, enumeration items, named bits
     * or class fields of the documented element, for a `SEQUENCE OF` or `SET OF` those of its element type.
     */
    fun fieldsOf(comment: PsiElement): List<Pair<String, PsiElement>> {
        val documented = documentedElementOf(comment) ?: return emptyList()
        if (documented.node?.elementType == AsnTypes.CLASS_ASSIGNMENT) {
            return AsnClassSupport.fieldsOf(documented).mapNotNull { field ->
                AsnClassSupport.nameOf(field)?.let { it to field }
            }
        }
        val notation = documented.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi ?: return emptyList()
        val type = memberTypeOf(notation)?.node ?: return emptyList()

        val components = type.findChildByType(AsnTypes.COMPONENT_TYPE_LIST)?.psi
            ?.let(AsnComponentTypeSupport::componentTypesOf).orEmpty()
        val items = type.findChildByType(AsnTypes.ENUMERATION_ITEM_LIST)?.psi
            ?.let(AsnEnumerationSupport::enumerationItemsOf).orEmpty()
        val bits = type.findChildByType(AsnTypes.NAMED_BIT_LIST)?.psi
            ?.let(AsnNamedBitSupport::namedBitsOf).orEmpty()
        return (components + items + bits).mapNotNull(::named)
    }

    private fun named(element: PsiElement): Pair<String, PsiElement>? =
        element.node?.getChildren(NAME_TOKENS)?.firstOrNull()?.text?.let { it to element }

    private fun moduleBodyOf(element: PsiElement): PsiElement? {
        AsnDefinedValueSupport.ownerModuleBody(element)?.let { return it }
        return moduleBehind(element)?.node?.findChildByType(AsnTypes.MODULE_BODY)?.psi
    }

    /** The module [comment] stands in front of, or `null` if it stands somewhere else. */
    private fun moduleBehind(comment: PsiElement): PsiElement? =
        generateSequence(comment.nextSibling) { it.nextSibling }
            .firstOrNull { it !is PsiWhiteSpace && it !is PsiComment }
            ?.takeIf { it.node?.elementType == AsnTypes.MODULE_DEFINITION }
}
