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

package org.pcsoft.intellij.plugin.asn1.structure

import com.intellij.lang.Language
import com.intellij.psi.PsiElement
import com.intellij.psi.tree.IElementType
import com.intellij.ui.breadcrumbs.BreadcrumbsProvider
import org.pcsoft.intellij.plugin.asn1.language.AsnLanguage
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnCollectionTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType
import javax.swing.Icon

/**
 * The breadcrumbs and sticky lines of ASN.1 files.
 *
 * The breadcrumbs show the path from the module to the element at the caret. A crumb is shown for a module, a value
 * assignment, a type assignment, a named component or element type, an enumeration item, a named bit, a named value, a
 * chosen `CHOICE` alternative and an element of a value list (`[0]`). An element whose name is not typed yet gets no
 * crumb. The icons are the ones of the structure view, the one of a type assignment is always its own, whatever type it
 * assigns; enumeration items and named bits, which the structure view does not show, have none.
 *
 * A class assignment and every field of it is a crumb as well (`&code`, the type fields with their own icon). Inside the
 * `WITH SYNTAX` list of a class the path leads to the field the written part belongs to, the list and its groups have
 * no crumb ([getParent]).
 *
 * The sticky lines are a subset of the crumbs: the module, every class assignment and every named `SEQUENCE`, `SET` and
 * `CHOICE`, including a type assignment of such a type, see [acceptStickyElement]. The fields of a class are no sticky
 * lines.
 */
class AsnBreadcrumbsProvider : BreadcrumbsProvider {
    override fun getLanguages(): Array<Language> = arrayOf(AsnLanguage)

    override fun acceptElement(element: PsiElement): Boolean = labelOf(element) != null

    /**
     * The parent of [element] in the path of the crumbs: the field of a class for everything written in its `WITH SYNTAX`
     * list (the field the written part belongs to), otherwise the PSI parent.
     */
    override fun getParent(element: PsiElement): PsiElement? {
        if (AsnClassSupport.isInSyntax(element)) {
            AsnClassSupport.fieldOf(element)?.let { return it }
        }
        return element.parent
    }

    /**
     * Whether the first line of [element] stays visible at the top of the editor while the rest of it is scrolled.
     *
     * This applies to a module and, at any depth, to a declaration or a named value of a `SEQUENCE`, `SET` or
     * `CHOICE`. A declaration of a list of such structures (`SEQUENCE OF SET { ... }`) counts as well, because the
     * element type has no line of its own. A type assignment counts by the type it assigns, although its icon is
     * always the one of a type assignment. A value without a name of its own, a bare `{ ... }`, never counts.
     */
    override fun acceptStickyElement(element: PsiElement): Boolean {
        // Only the unnamed element of a value list is a crumb of this type.
        if (element.node?.elementType == AsnTypes.VALUE_NOTATION) return false
        return when (stickyKindOf(element)) {
            AsnStructureKind.MODULE, AsnStructureKind.SEQUENCE, AsnStructureKind.SET, AsnStructureKind.CHOICE,
            AsnStructureKind.CLASS,
                -> true
            AsnStructureKind.SEQUENCE_OF, AsnStructureKind.SET_OF -> declaresListOfStructures(element)
            AsnStructureKind.VALUE, AsnStructureKind.TYPE, AsnStructureKind.COMPONENT, AsnStructureKind.TYPE_FIELD,
            AsnStructureKind.OBJECT, AsnStructureKind.OBJECT_SET, null,
                -> false
        }
    }

    /** The kind that decides whether [element] is a sticky line: for a type assignment the kind of its type. */
    private fun stickyKindOf(element: PsiElement): AsnStructureKind? =
        if (element.node?.elementType == AsnTypes.TYPE_ASSIGNMENT && labelOf(element) != null) {
            kindOfType(element.child(AsnTypes.TYPE_NOTATION), AsnStructureKind.TYPE)
        } else {
            kindOf(element)
        }

    override fun getElementInfo(element: PsiElement): String = labelOf(element).orEmpty()

    override fun getElementIcon(element: PsiElement): Icon? = kindOf(element)?.icon

    /** The name together with the declared type, for the elements which declare one. */
    override fun getElementTooltip(element: PsiElement): String? {
        val label = labelOf(element) ?: return null
        val type = element.child(AsnTypes.TYPE_NOTATION)?.let(AsnTypeResolver::writtenTypeOf)
        return if (type.isNullOrEmpty()) null else "$label : $type"
    }

    private fun labelOf(element: PsiElement): String? {
        // An element of a value list is known by its position, even if it names the element type.
        if (isInValueList(element)) return indexOf(element)?.let { "[$it]" }
        return when (element.node?.elementType) {
            AsnTypes.MODULE_DEFINITION -> element.child(AsnTypes.MODULE_IDENTIFIER)?.firstChild?.text
            AsnTypes.VALUE_ASSIGNMENT, AsnTypes.OBJECT_ASSIGNMENT, AsnTypes.COMPONENT_TYPE, AsnTypes.NAMED_TYPE,
            AsnTypes.ENUMERATION_ITEM,
            AsnTypes.NAMED_BIT,
                -> element.child(AsnTypes.IDENTIFIER)?.text

            AsnTypes.TYPE_ASSIGNMENT, AsnTypes.CLASS_ASSIGNMENT, AsnTypes.OBJECT_SET_ASSIGNMENT ->
                element.child(AsnTypes.UPPER_REFERENCE)?.text
            AsnTypes.CLASS_FIELD -> AsnClassSupport.nameOf(element)?.let { "&$it" }
            AsnTypes.NAMED_VALUE -> element.child(AsnTypes.NAMED_VALUE_REF)?.text
            AsnTypes.CHOICE_VALUE -> element.child(AsnTypes.CHOICE_VALUE_REF)?.text
            else -> null
        }
    }

    private fun kindOf(element: PsiElement): AsnStructureKind? {
        if (labelOf(element) == null) return null
        val type = element.node?.elementType
        if (isInValueList(element)) {
            return kindOfValue(if (type == AsnTypes.VALUE_NOTATION) element else element.child(AsnTypes.VALUE_NOTATION))
        }
        return when (type) {
            AsnTypes.MODULE_DEFINITION -> AsnStructureKind.MODULE
            AsnTypes.VALUE_ASSIGNMENT -> kindOfType(element.child(AsnTypes.TYPE_NOTATION), AsnStructureKind.VALUE)
            AsnTypes.TYPE_ASSIGNMENT -> AsnStructureKind.TYPE
            AsnTypes.CLASS_ASSIGNMENT -> AsnStructureKind.CLASS
            AsnTypes.OBJECT_ASSIGNMENT -> AsnStructureKind.OBJECT
            AsnTypes.OBJECT_SET_ASSIGNMENT -> AsnStructureKind.OBJECT_SET
            AsnTypes.CLASS_FIELD ->
                if (AsnClassSupport.kindOf(element) == AsnClassSupport.FieldKind.TYPE) AsnStructureKind.TYPE_FIELD else AsnStructureKind.COMPONENT

            AsnTypes.COMPONENT_TYPE, AsnTypes.NAMED_TYPE ->
                kindOfType(element.child(AsnTypes.TYPE_NOTATION), AsnStructureKind.COMPONENT)

            AsnTypes.NAMED_VALUE, AsnTypes.CHOICE_VALUE -> kindOfValue(element.child(AsnTypes.VALUE_NOTATION))
            else -> null
        }
    }

    /** Whether [element] declares a list whose element type, at any depth, is a `SEQUENCE`, `SET` or `CHOICE`. */
    private fun declaresListOfStructures(element: PsiElement): Boolean =
        generateSequence(element.child(AsnTypes.TYPE_NOTATION), AsnCollectionTypeSupport::elementTypeNotationOf)
            .any { AsnConstraintSupport.builtinTypeOf(it) in STRUCTURE_TYPES }

    /** The kind of a part of a value, decided by the type the value belongs to. */
    private fun kindOfValue(valueNotation: PsiElement?): AsnStructureKind = kindOfType(
        valueNotation?.let(AsnComponentTypeSupport::governingTypeNotation),
        AsnStructureKind.COMPONENT,
    )

    private fun kindOfType(typeNotation: PsiElement?, fallback: AsnStructureKind): AsnStructureKind =
        structureKindOf(typeNotation?.let(AsnConstraintSupport::builtinTypeOf), fallback)

    private fun isInValueList(element: PsiElement): Boolean =
        element.parent?.node?.elementType == AsnTypes.VALUE_LIST

    /** The position of [element] among the entries of its value list, or `null` if it is no entry. */
    private fun indexOf(element: PsiElement): Int? {
        if (!isEntry(element)) return null
        return generateSequence(element.prevSibling) { it.prevSibling }.count(::isEntry)
    }

    private fun isEntry(element: PsiElement): Boolean {
        val type = element.node?.elementType
        return type == AsnTypes.VALUE_NOTATION || type == AsnTypes.NAMED_VALUE
    }

    private fun PsiElement.child(type: IElementType): PsiElement? = node?.findChildByType(type)?.psi

    private companion object {
        private val STRUCTURE_TYPES = setOf(AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET, AsnBuiltinType.CHOICE)
    }
}
