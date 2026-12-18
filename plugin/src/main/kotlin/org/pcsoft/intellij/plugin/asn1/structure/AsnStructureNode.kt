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

import com.intellij.openapi.util.TextRange
import com.intellij.psi.PsiComment
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiWhiteSpace
import com.intellij.psi.tree.IElementType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnCollectionTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnComponentTypeSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeResolver
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnBuiltinType

/**
 * What the user wants to see in the structure view.
 *
 * @property attributes Whether `OPTIONAL` and `DEFAULT` are shown.
 * @property constraints Whether constraints are shown.
 * @property values Whether assigned values, including the element nodes of lists, are shown.
 * @property compact Whether a chain of nested lists is written in one line.
 */
data class AsnStructureOptions(
    val attributes: Boolean = true,
    val constraints: Boolean = false,
    val values: Boolean = false,
    val compact: Boolean = false,
)

/**
 * The kind of a node, which decides its icon. [TYPE] is the one of every type assignment, whatever type it assigns;
 * [CLASS] is the one of an information object class assignment and [TYPE_FIELD] the one of a type field of a class
 * (`&Argument`), [OBJECT] is the one of an information object assignment and [OBJECT_SET] the one of an information object
 * set assignment (and of an element of a set that names a set), a value field of a class has the kind [COMPONENT].
 */
enum class AsnStructureKind { MODULE, VALUE, TYPE, COMPONENT, SEQUENCE, SET, CHOICE, SEQUENCE_OF, SET_OF, CLASS, OBJECT, OBJECT_SET, TYPE_FIELD }

/**
 * The kind of a part of a node's label, which decides its text attributes. [SYNTAX] is the phrase of the `WITH SYNTAX`
 * list of a class that belongs to a field, shown in gray behind it.
 */
enum class AsnStructurePartKind { NAME, TYPE, CONSTRAINT, ATTRIBUTE, VALUE, SYNTAX }

/**
 * A part of a node's label. The [text] carries its own leading spacing, so the label is the plain concatenation of
 * all parts.
 */
data class AsnStructurePart(val kind: AsnStructurePartKind, val text: String)

/**
 * A node of the structure of an ASN.1 file. Everything a node shows is read from the PSI when it is asked for, so a
 * node which the platform keeps across an edit never shows outdated text. Incomplete input yields fewer parts and
 * children, never an exception.
 *
 * @property element The PSI element the node stands for and navigates to.
 */
class AsnStructureNode private constructor(
    private val role: Role,
    val element: PsiElement,
    private val index: Int,
    private val insideElement: Boolean,
    private val type: () -> PsiElement?,
    private val value: () -> PsiElement?,
) {
    private enum class Role { FILE, MODULE, ASSIGNMENT, COMPONENT, ELEMENT_TYPE, ELEMENT, CLASS, CLASS_FIELD, OBJECT, OBJECT_SET, SET_ELEMENT }

    /** The name of the node, or `null` for the unnamed element type of a list and for incomplete input. */
    val name: String?
        get() = when (role) {
            Role.FILE -> (element as? PsiFile)?.name
            Role.MODULE -> element.child(AsnTypes.MODULE_IDENTIFIER)?.firstChild?.text
            Role.ASSIGNMENT -> (element.child(AsnTypes.IDENTIFIER) ?: element.child(AsnTypes.UPPER_REFERENCE))?.text
            Role.COMPONENT -> AsnComponentTypeSupport.nameOf(element)
            Role.ELEMENT_TYPE ->
                if (element.elementType() == AsnTypes.NAMED_TYPE) AsnComponentTypeSupport.nameOf(element) else null

            Role.ELEMENT -> "[$index]"
            Role.CLASS -> element.child(AsnTypes.UPPER_REFERENCE)?.text
            Role.CLASS_FIELD -> AsnClassSupport.nameOf(element)?.let { "&$it" }
            Role.OBJECT -> element.child(AsnTypes.IDENTIFIER)?.text
            Role.OBJECT_SET -> element.child(AsnTypes.UPPER_REFERENCE)?.text
            Role.SET_ELEMENT -> element.text
        }

    /** The key for alphabetical sorting: the element type of a list stays first, the elements keep their order. */
    val sortKey: String
        get() = when (role) {
            Role.ELEMENT_TYPE -> ""
            Role.ELEMENT -> "[" + index.toString().padStart(SORT_DIGITS, '0')
            else -> name.orEmpty()
        }

    /** The kind of the node. */
    val kind: AsnStructureKind
        get() = when {
            role == Role.FILE || role == Role.MODULE -> AsnStructureKind.MODULE
            role == Role.CLASS -> AsnStructureKind.CLASS
            role == Role.OBJECT -> AsnStructureKind.OBJECT
            role == Role.OBJECT_SET -> AsnStructureKind.OBJECT_SET
            role == Role.SET_ELEMENT ->
                if (AsnObjectSetSupport.resolveElement(element)?.elementType() == AsnTypes.OBJECT_SET_ASSIGNMENT) {
                    AsnStructureKind.OBJECT_SET
                } else {
                    AsnStructureKind.OBJECT
                }
            role == Role.CLASS_FIELD ->
                if (AsnClassSupport.kindOf(element) == AsnClassSupport.FieldKind.TYPE) AsnStructureKind.TYPE_FIELD else AsnStructureKind.COMPONENT
            role == Role.ASSIGNMENT && element.elementType() == AsnTypes.TYPE_ASSIGNMENT -> AsnStructureKind.TYPE
            role == Role.ASSIGNMENT -> structureKindOf(builtinType(), AsnStructureKind.VALUE)
            else -> structureKindOf(builtinType(), AsnStructureKind.COMPONENT)
        }

    /** The parts of the label as far as [options] ask for them. Name and type are always part of it. */
    fun parts(options: AsnStructureOptions): List<AsnStructurePart> {
        if (!element.isValid) return emptyList()
        val parts = mutableListOf<AsnStructurePart>()
        name?.let { parts += AsnStructurePart(AsnStructurePartKind.NAME, it) }
        if (role == Role.FILE || role == Role.MODULE || role == Role.SET_ELEMENT) return parts

        if (role == Role.OBJECT || role == Role.OBJECT_SET) {
            element.child(AsnTypes.DEFINED_CLASS)?.text?.let { parts += AsnStructurePart(AsnStructurePartKind.TYPE, " : $it") }
            return parts
        }
        type()?.let { addType(parts, it, options) }
        if (options.attributes && role == Role.COMPONENT) {
            element.child(AsnTypes.COMPONENT_OPTIONALITY)?.let {
                parts += AsnStructurePart(AsnStructurePartKind.ATTRIBUTE, "  " + singleLine(it, VALUE_LIMIT))
            }
        }
        if (role == Role.CLASS_FIELD) addFieldParts(parts, options)
        if (options.values) {
            value()?.takeUnless(::isShownByChildren)?.let {
                val text = singleLine(it, VALUE_LIMIT)
                if (text.isNotEmpty()) parts += AsnStructurePart(AsnStructurePartKind.VALUE, "  = $text")
            }
        }
        return parts
    }

    /** The child nodes as far as [options] ask for them. */
    fun children(options: AsnStructureOptions): List<AsnStructureNode> {
        if (!element.isValid) return emptyList()
        return when (role) {
            Role.FILE -> element.childrenOfType(AsnTypes.MODULE_DEFINITION).map { simple(Role.MODULE, it) }
            Role.MODULE -> element.child(AsnTypes.MODULE_BODY)?.children
                ?.filter {
                    it.elementType() == AsnTypes.VALUE_ASSIGNMENT || it.elementType() == AsnTypes.TYPE_ASSIGNMENT ||
                        it.elementType() == AsnTypes.CLASS_ASSIGNMENT || it.elementType() == AsnTypes.OBJECT_ASSIGNMENT ||
                        it.elementType() == AsnTypes.OBJECT_SET_ASSIGNMENT
                }
                .orEmpty()
                .map { assignment ->
                    if (assignment.elementType() == AsnTypes.CLASS_ASSIGNMENT) {
                        simple(Role.CLASS, assignment)
                    } else if (assignment.elementType() == AsnTypes.OBJECT_ASSIGNMENT) {
                        simple(Role.OBJECT, assignment)
                    } else if (assignment.elementType() == AsnTypes.OBJECT_SET_ASSIGNMENT) {
                        simple(Role.OBJECT_SET, assignment)
                    } else {
                        AsnStructureNode(
                            Role.ASSIGNMENT, assignment, 0, false,
                            { assignment.child(AsnTypes.TYPE_NOTATION) },
                            { assignment.child(AsnTypes.VALUE_NOTATION) },
                        )
                    }
                }

            // The elements of an information object set, in the order they are written.
            Role.OBJECT_SET -> AsnObjectSetSupport.elementsOf(element).map { simple(Role.SET_ELEMENT, it) }

            // The fields of a class; the `WITH SYNTAX` list has no node, it is a hint behind its field.
            Role.CLASS -> AsnClassSupport.fieldsOf(element).map { field ->
                AsnStructureNode(
                    Role.CLASS_FIELD, field, 0, false,
                    { AsnClassSupport.typeNotationOf(field) },
                    { null },
                )
            }

            else -> {
                val typeNotation = type() ?: return emptyList()
                // Only structures that are written out are shown, never the ones a type name merely refers to.
                if (!isWrittenOut(typeNotation)) return emptyList()
                if (builtinType()?.isCollection == true) collectionChildren(typeNotation, options)
                else componentNodes(typeNotation)
            }
        }
    }

    /**
     * The text ranges the node stands for, used to find the problems to mark it with. Below an element of a list
     * only the value counts, a problem of the declaration belongs to the element type.
     */
    fun ranges(): List<TextRange> {
        if (!element.isValid) return emptyList()
        if (role != Role.COMPONENT) return listOf(element.textRange)
        val assigned = value()?.parent
            ?.takeIf { it.elementType() == AsnTypes.NAMED_VALUE || it.elementType() == AsnTypes.CHOICE_VALUE }
        return listOfNotNull(element.takeUnless { insideElement }?.textRange, assigned?.textRange)
    }

    private fun builtinType(): AsnBuiltinType? = type()?.let(AsnConstraintSupport::builtinTypeOf)

    /** The `UNIQUE`, `OPTIONAL` and `DEFAULT` of a field of a class and its phrase of the `WITH SYNTAX` list. */
    private fun addFieldParts(parts: MutableList<AsnStructurePart>, options: AsnStructureOptions) {
        if (options.attributes) {
            AsnClassSupport.uniqueOf(element)?.let { parts += AsnStructurePart(AsnStructurePartKind.ATTRIBUTE, "  UNIQUE") }
            AsnClassSupport.optionalityOf(element)?.let {
                parts += AsnStructurePart(AsnStructurePartKind.ATTRIBUTE, "  " + singleLine(it, VALUE_LIMIT))
            }
        }
        AsnClassSupport.syntaxOf(element)?.takeIf { it.isNotEmpty() }?.let {
            val text = if (it.length > SYNTAX_LIMIT) it.take(SYNTAX_LIMIT).trimEnd() + "…" else it
            parts += AsnStructurePart(AsnStructurePartKind.SYNTAX, "  $text")
        }
    }

    private fun addType(
        parts: MutableList<AsnStructurePart>,
        typeNotation: PsiElement,
        options: AsnStructureOptions,
    ) {
        val separator = if (parts.isEmpty()) "" else " : "
        val compact = options.compact && isWrittenCollection(typeNotation)
        if (compact) {
            addCompactType(parts, typeNotation, options, separator)
            return
        }
        // The name of the type assignment if the type is only a reference to one, which is not expanded.
        val phrase = AsnTypeResolver.writtenTypeOf(typeNotation)
        if (phrase.isEmpty()) return
        parts += AsnStructurePart(AsnStructurePartKind.TYPE, separator + phrase)
        addConstraints(parts, typeNotation, options, VALUE_LIMIT)
    }

    /** Writes a chain of lists in ASN.1 notation, every constraint right behind the level it belongs to. */
    private fun addCompactType(
        parts: MutableList<AsnStructurePart>,
        typeNotation: PsiElement,
        options: AsnStructureOptions,
        separator: String,
    ) {
        var level = typeNotation
        var prefix = separator
        while (isWrittenCollection(level)) {
            val keyword = AsnBuiltinType.typeTokensOf(level).firstOrNull()?.text ?: return
            parts += AsnStructurePart(AsnStructurePartKind.TYPE, prefix + keyword)
            addConstraints(parts, level, options, COMPACT_CONSTRAINT_LIMIT)
            val elementName = AsnCollectionTypeSupport.namedElementOf(level)?.let(AsnComponentTypeSupport::nameOf)
            parts += AsnStructurePart(AsnStructurePartKind.TYPE, " OF" + elementName?.let { " $it" }.orEmpty())
            level = AsnCollectionTypeSupport.elementTypeNotationOf(level) ?: return
            prefix = " "
        }
        val phrase = AsnTypeResolver.writtenTypeOf(level)
        if (phrase.isEmpty()) return
        parts += AsnStructurePart(AsnStructurePartKind.TYPE, " $phrase")
        addConstraints(parts, level, options, COMPACT_CONSTRAINT_LIMIT)
    }

    private fun addConstraints(
        parts: MutableList<AsnStructurePart>,
        typeNotation: PsiElement,
        options: AsnStructureOptions,
        limit: Int,
    ) {
        if (!options.constraints) return
        AsnConstraintSupport.constraintsOf(typeNotation).forEach {
            parts += AsnStructurePart(AsnStructurePartKind.CONSTRAINT, " " + singleLine(it, limit))
        }
    }

    /** Whether the children show [valueNotation] in detail, so the node itself does not repeat it. */
    private fun isShownByChildren(valueNotation: PsiElement): Boolean {
        val typeNotation = type() ?: return false
        // The children of a type that is only named are not shown, so the node has to show the value itself.
        if (!isWrittenOut(typeNotation)) return false
        val builtinType = builtinType() ?: return false
        if (builtinType.isCollection) return entriesOf(valueNotation).isNotEmpty()
        if (componentTypesOf(typeNotation).isEmpty()) return false
        return when (builtinType) {
            AsnBuiltinType.SEQUENCE, AsnBuiltinType.SET -> valueNotation.child(AsnTypes.NAMED_VALUE_LIST)
                ?.let { AsnComponentTypeSupport.namedValuesOf(it).isNotEmpty() } == true

            AsnBuiltinType.CHOICE -> valueNotation.child(AsnTypes.CHOICE_VALUE) != null
            else -> false
        }
    }

    private fun collectionChildren(typeNotation: PsiElement, options: AsnStructureOptions): List<AsnStructureNode> {
        val declared = when {
            // The type of an element is described by the element type of the list itself.
            role == Role.ELEMENT -> emptyList()
            options.compact -> componentNodes(innermostElementTypeOf(typeNotation), withValues = false)
            else -> listOfNotNull(elementTypeNode(typeNotation))
        }
        return if (options.values) declared + elementNodes() else declared
    }

    private fun innermostElementTypeOf(typeNotation: PsiElement): PsiElement? {
        var level: PsiElement? = typeNotation
        while (level != null && isWrittenCollection(level)) {
            level = AsnCollectionTypeSupport.elementTypeNotationOf(level)
        }
        return level
    }

    private fun elementTypeNode(typeNotation: PsiElement): AsnStructureNode? {
        val elementType = AsnCollectionTypeSupport.elementTypeNotationOf(typeNotation) ?: return null
        val declaration = AsnCollectionTypeSupport.namedElementOf(typeNotation) ?: elementType
        return AsnStructureNode(
            Role.ELEMENT_TYPE, declaration, 0, insideElement,
            { type()?.let(AsnCollectionTypeSupport::elementTypeNotationOf) },
            { null },
        )
    }

    private fun elementNodes(): List<AsnStructureNode> =
        value()?.let(::entriesOf).orEmpty().mapIndexed { position, entry ->
            AsnStructureNode(
                Role.ELEMENT, entry, position, true,
                { type()?.let(AsnCollectionTypeSupport::elementTypeNotationOf) },
                {
                    if (entry.elementType() == AsnTypes.NAMED_VALUE) entry.child(AsnTypes.VALUE_NOTATION)
                    else entry
                },
            )
        }

    private fun entriesOf(valueNotation: PsiElement): List<PsiElement> =
        valueNotation.child(AsnTypes.VALUE_LIST)?.children
            ?.filter { it.elementType() == AsnTypes.VALUE_NOTATION || it.elementType() == AsnTypes.NAMED_VALUE }
            .orEmpty()

    /** The components [typeNotation] declares itself; the ones of a type it only names are not part of it. */
    private fun componentTypesOf(typeNotation: PsiElement): List<PsiElement> =
        typeNotation.takeIf(::isWrittenOut)?.child(AsnTypes.COMPONENT_TYPE_LIST)
            ?.let(AsnComponentTypeSupport::componentTypesOf).orEmpty()

    private fun componentNodes(typeNotation: PsiElement?, withValues: Boolean = true): List<AsnStructureNode> =
        typeNotation?.let(::componentTypesOf).orEmpty().map { component ->
            AsnStructureNode(
                Role.COMPONENT, component, 0, insideElement,
                { component.child(AsnTypes.TYPE_NOTATION) },
                { if (withValues) assignedValueOf(component) else null },
            )
        }

    /** The value this node's value assigns to [component], or `null` if it assigns none. */
    private fun assignedValueOf(component: PsiElement): PsiElement? {
        val valueNotation = value() ?: return null
        val componentName = AsnComponentTypeSupport.nameOf(component) ?: return null
        val choice = valueNotation.child(AsnTypes.CHOICE_VALUE)
        if (builtinType() == AsnBuiltinType.CHOICE) {
            return choice?.takeIf { it.child(AsnTypes.CHOICE_VALUE_REF)?.text == componentName }
                ?.child(AsnTypes.VALUE_NOTATION)
        }
        return valueNotation.child(AsnTypes.NAMED_VALUE_LIST)
            ?.let(AsnComponentTypeSupport::namedValuesOf)
            ?.firstOrNull { it.child(AsnTypes.NAMED_VALUE_REF)?.text == componentName }
            ?.child(AsnTypes.VALUE_NOTATION)
    }

    /** Factory and text helpers. */
    companion object {
        private const val VALUE_LIMIT = 40
        private const val COMPACT_CONSTRAINT_LIMIT = 20
        private const val SYNTAX_LIMIT = 60
        private const val SORT_DIGITS = 10

        /** The invisible root node of [file], whose children are the modules. */
        fun root(file: PsiFile): AsnStructureNode = simple(Role.FILE, file)

        private fun simple(role: Role, element: PsiElement): AsnStructureNode =
            AsnStructureNode(role, element, 0, false, { null }, { null })

        private fun PsiElement.elementType(): IElementType? = node?.elementType

        /** Whether [typeNotation] is written out, as opposed to the name of a type assignment. */
        private fun isWrittenOut(typeNotation: PsiElement): Boolean = AsnTypeResolver.definedTypeOf(typeNotation) == null

        private fun isWrittenCollection(typeNotation: PsiElement): Boolean =
            isWrittenOut(typeNotation) && AsnConstraintSupport.builtinTypeOf(typeNotation)?.isCollection == true

        private fun PsiElement.child(type: IElementType): PsiElement? = node?.findChildByType(type)?.psi

        private fun PsiElement.childrenOfType(type: IElementType): List<PsiElement> =
            children.filter { it.node?.elementType == type }

        /** The text of [element] in one line without comments, cut off behind [limit] characters. */
        private fun singleLine(element: PsiElement, limit: Int): String {
            val text = StringBuilder()
            fun append(current: PsiElement) {
                // One character more than the limit is enough to know that the text has to be cut off.
                if (text.length > limit) return
                when {
                    current is PsiWhiteSpace || current is PsiComment ->
                        if (text.isNotEmpty() && text.last() != ' ') text.append(' ')

                    current.firstChild == null -> text.append(current.text.replace('\r', ' ').replace('\n', ' '))
                    else -> generateSequence(current.firstChild) { it.nextSibling }.forEach(::append)
                }
            }
            append(element)
            val result = text.toString().trim()
            return if (result.length > limit) result.take(limit).trimEnd() + "…" else result
        }
    }
}
