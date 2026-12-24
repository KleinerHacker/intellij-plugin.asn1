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

import com.intellij.psi.PsiElement

/**
 * Null-safe PSI queries around information object assignments (X.681 clause 11, e.g.
 * `read OPERATION ::= { CODE 1 ARGUMENT INTEGER }`). The parser reads the body of an object as a flat, tolerant sequence
 * of items; this is where it is told which item belongs to which field of the class, in the raw notation
 * (`&code 1`) as well as in the notation of the `WITH SYNTAX` list of the class. Works on incomplete trees: every query
 * answers `null`, `false` or an empty list instead of failing when the expected structure is not there.
 */
object AsnObjectSupport {
    /**
     * The notation the body of an object is written in.
     */
    enum class Mode {
        /** The raw notation: every field is introduced by its name with an ampersand (`&code 1`). */
        RAW,

        /** The notation of the `WITH SYNTAX` list of the class (`CODE 1`). */
        SYNTAX,

        /** The body has no item yet. */
        EMPTY,
    }

    /**
     * A field set by an object.
     *
     * @property name The element that introduces the field: its name in the raw notation, the literal word of the
     * `WITH SYNTAX` list otherwise, the first value if the syntax has no literal in front of it.
     * @property field The `classField` the entry sets, or `null` if the class has no such field.
     * @property values The items that make up the setting: the value, or the words of a type.
     */
    class Entry(val name: PsiElement, val field: PsiElement?, val values: List<PsiElement>)

    /**
     * What a body sets.
     *
     * @property mode The notation of the body.
     * @property entries Every field set, in order.
     * @property strays The items that belong to no field, e.g. a word the `WITH SYNTAX` list does not know.
     */
    class Layout(val mode: Mode, val entries: List<Entry>, val strays: List<PsiElement>)

    /**
     * The `objectAssignment` that contains [element], or `null` if it is not inside one.
     */
    fun ownerObjectOf(element: PsiElement): PsiElement? =
        generateSequence(element) { it.parent }.firstOrNull { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT }

    /**
     * The `objectBody` of [objectAssignment], or `null` if it is missing (incomplete input).
     */
    fun bodyOf(objectAssignment: PsiElement): PsiElement? =
        objectAssignment.node?.findChildByType(AsnTypes.OBJECT_BODY)?.psi

    /**
     * The `definedClass` of [objectAssignment], or `null` if it is missing (incomplete input).
     */
    fun definedClassOf(objectAssignment: PsiElement): PsiElement? =
        objectAssignment.node?.findChildByType(AsnTypes.DEFINED_CLASS)?.psi

    /**
     * The declared name of [objectAssignment] (its leading `IDENTIFIER`), or `null` if it is missing.
     */
    fun nameOf(objectAssignment: PsiElement): String? =
        objectAssignment.node?.findChildByType(AsnTypes.IDENTIFIER)?.psi?.text

    /**
     * Every `objectAssignment` declared directly inside [moduleBody], in order.
     */
    fun objectAssignmentsOf(moduleBody: PsiElement): List<PsiElement> =
        moduleBody.children.filter { it.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT }

    /**
     * The `objectAssignment` declared inside [moduleBody] whose name equals [name], or `null` if there is none.
     */
    fun objectAssignmentByName(moduleBody: PsiElement, name: String): PsiElement? =
        objectAssignmentsOf(moduleBody).firstOrNull { nameOf(it) == name }

    /**
     * The `classAssignment` declared inside [moduleBody] whose name equals [name], or `null` if there is none.
     */
    fun classAssignmentByName(moduleBody: PsiElement, name: String): PsiElement? =
        moduleBody.children.firstOrNull {
            it.node?.elementType == AsnTypes.CLASS_ASSIGNMENT && AsnTypeAssignmentSupport.nameOf(it) == name
        }

    /**
     * The `classAssignment` the `definedClass` [definedClass] names, looked up in its own module, or `null`.
     */
    fun classOfDefinedClass(definedClass: PsiElement): PsiElement? {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(definedClass) ?: return null
        return classAssignmentByName(moduleBody, definedClass.text)
    }

    /**
     * The `classAssignment` [objectAssignment] is an instance of, or `null` if it is unknown.
     */
    fun classOf(objectAssignment: PsiElement): PsiElement? =
        classOfDefinedClass(definedClassOf(objectAssignment) ?: return null)

    /**
     * Whether [body] is the body of an object itself, not one nested in it (the value of a field).
     */
    fun isTopBody(body: PsiElement): Boolean = body.parent?.node?.elementType == AsnTypes.OBJECT_ASSIGNMENT

    /**
     * Assigns the items of the body of [objectAssignment] to the fields of its class. The body is read in the raw
     * notation if it contains a field written with an ampersand, otherwise in the notation of the `WITH SYNTAX` list: a
     * word of the body that is a literal of that list starts the setting of the field the literal introduces, the
     * items behind it up to the next literal are its values (one for a value field, any number for a type field).
     * Without a class or a body the layout is empty.
     */
    fun layoutOf(objectAssignment: PsiElement): Layout {
        val body = bodyOf(objectAssignment) ?: return Layout(Mode.EMPTY, emptyList(), emptyList())
        val classAssignment = classOf(objectAssignment)
        val items = body.children.filterNot { isComma(it) }
        if (items.isEmpty()) return Layout(Mode.EMPTY, emptyList(), emptyList())
        return if (items.any { it.node?.elementType == AsnTypes.OBJECT_FIELD_SETTING }) {
            rawLayout(items, classAssignment)
        } else {
            syntaxLayout(items, classAssignment)
        }
    }

    private fun isComma(item: PsiElement): Boolean =
        item.node?.elementType == AsnTypes.OBJECT_WORD && item.firstChild?.node?.elementType == AsnTypes.COMMA

    private fun isWord(item: PsiElement): Boolean =
        item.node?.elementType == AsnTypes.OBJECT_WORD && item.firstChild?.node?.elementType == AsnTypes.UPPER_REFERENCE

    private fun rawLayout(items: List<PsiElement>, classAssignment: PsiElement?): Layout {
        val entries = ArrayList<Entry>()
        val strays = ArrayList<PsiElement>()
        for (item in items) {
            if (item.node?.elementType != AsnTypes.OBJECT_FIELD_SETTING) {
                strays += item
                continue
            }
            val ref = item.node?.findChildByType(AsnTypes.OBJECT_FIELD_REF)?.psi
            val field = ref?.text?.let { name -> classAssignment?.let { AsnClassSupport.fieldByName(it, name) } }
            entries += Entry(ref ?: item, field, item.children.filter { it != ref })
        }
        return Layout(Mode.RAW, entries, strays)
    }

    private fun syntaxLayout(items: List<PsiElement>, classAssignment: PsiElement?): Layout {
        val literals = classAssignment?.let(::literalsOf).orEmpty()
        val entries = ArrayList<Entry>()
        val strays = ArrayList<PsiElement>()
        val leading = ArrayList<PsiElement>()
        var name: PsiElement? = null
        var field: PsiElement? = null
        var values = ArrayList<PsiElement>()

        fun finish() {
            val start = name ?: return
            val current = field
            var kept: List<PsiElement> = values
            if (current == null) {
                strays += values
                kept = emptyList()
            } else if (AsnClassSupport.kindOf(current) == AsnClassSupport.FieldKind.VALUE) {
                // A value field has exactly one value; a word where it is expected is no value.
                val value = values.firstOrNull()?.takeIf { !isWord(it) }
                strays += values.filter { it != value }
                kept = listOfNotNull(value)
            }
            entries += Entry(start, current, kept)
        }

        for (item in items) {
            val text = if (isWord(item)) item.text else null
            if (text != null && text in literals) {
                finish()
                name = item
                field = literals[text]
                values = ArrayList()
            } else if (name == null) {
                leading += item
            } else {
                values += item
            }
        }
        finish()
        if (leading.isNotEmpty()) assignLeading(leading, classAssignment, entries, strays)
        return Layout(Mode.SYNTAX, entries, strays)
    }

    /**
     * Assigns the items in front of the first literal to the references the `WITH SYNTAX` list of the class starts
     * with (`{ &code &Argument ... }`), in order: one item for a value field, all the others for a type field.
     */
    private fun assignLeading(
        leading: List<PsiElement>,
        classAssignment: PsiElement?,
        entries: MutableList<Entry>,
        strays: MutableList<PsiElement>,
    ) {
        val syntaxList = classAssignment?.let { AsnClassSupport.syntaxListOf(it) }
        val fields = syntaxList?.children
            ?.takeWhile { it.node?.elementType == AsnTypes.SYNTAX_FIELD_REF }
            ?.mapNotNull { AsnClassSupport.resolveRef(it) }
            .orEmpty()
        var position = 0
        val added = ArrayList<Entry>()
        for (field in fields) {
            if (position >= leading.size) break
            val count = if (AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE) leading.size - position else 1
            val taken = leading.subList(position, position + count)
            added += Entry(taken.first(), field, taken.toList())
            position += count
        }
        entries.addAll(0, added)
        strays += leading.drop(position)
    }

    /**
     * The literals of the `WITH SYNTAX` list of [classAssignment], each with the field it introduces (the field of the
     * reference or group behind it); the first literal of a text wins. A literal without a field maps to `null`.
     */
    private fun literalsOf(classAssignment: PsiElement): Map<String, PsiElement?> {
        val syntaxList = AsnClassSupport.syntaxListOf(classAssignment) ?: return emptyMap()
        val literals = LinkedHashMap<String, PsiElement?>()
        fun visit(parent: PsiElement) {
            for (child in parent.children) {
                when (child.node?.elementType) {
                    AsnTypes.SYNTAX_WORD ->
                        if (child.firstChild?.node?.elementType == AsnTypes.UPPER_REFERENCE) {
                            literals.putIfAbsent(child.text, AsnClassSupport.fieldOf(child))
                        }

                    AsnTypes.SYNTAX_GROUP -> visit(child)
                }
            }
        }
        visit(syntaxList)
        return literals
    }

    /**
     * The first literal of the `WITH SYNTAX` list of [classAssignment] that introduces [field] (e.g. `CODE` for
     * `&code`), or `null` if the class has no such list or the field is not introduced by a literal.
     */
    fun literalFor(classAssignment: PsiElement, field: PsiElement): String? =
        literalsOf(classAssignment).entries.firstOrNull { it.value == field }?.key

    /**
     * The content of the body of [objectAssignment], written in one line in the notation of the `WITH SYNTAX` list of its
     * class (`CODE 1 ARGUMENT INTEGER`), although it is written in the raw notation (`&code 1, &Argument INTEGER`): every
     * setting gets the literal of its field in front of its value, in the order of the list. A setting whose field has no
     * literal (or no field at all) is written with its value only, in front of the others, as the list starts with
     * references. `null` if the body is not in the raw notation, or if the class is unknown or has no `WITH SYNTAX` list.
     */
    fun syntaxTextOf(objectAssignment: PsiElement): String? {
        val layout = layoutOf(objectAssignment)
        if (layout.mode != Mode.RAW) return null
        val classAssignment = classOf(objectAssignment) ?: return null
        if (AsnClassSupport.syntaxListOf(classAssignment) == null) return null
        val literals = literalsOf(classAssignment).entries.toList()
        return layout.entries
            .map { entry -> literals.indexOfFirst { it.value == entry.field && entry.field != null } to entry }
            .sortedBy { it.first }
            .joinToString(" ") { (index, entry) ->
                val value = entry.values.joinToString(" ") { oneLine(it.text) }
                if (index >= 0) "${literals[index].key} $value".trim() else value
            }
            .trim()
    }

    private fun oneLine(text: String): String = text.trim().split(Regex("\\s+")).joinToString(" ")

    /**
     * The `classField` the element [element], written in the body of an object, belongs to: the field of its entry in
     * the layout of its object, or `null` if it belongs to none or the class is unknown.
     */
    fun fieldOf(element: PsiElement): PsiElement? {
        val objectAssignment = ownerObjectOf(element) ?: return null
        val layout = layoutOf(objectAssignment)
        return layout.entries.firstOrNull { entry ->
            entry.name == element || entry.values.any { it == element || isInside(element, it) }
        }?.field
    }

    private fun isInside(element: PsiElement, ancestor: PsiElement): Boolean =
        generateSequence(element) { it.parent }.any { it == ancestor }

    /**
     * The fields of [classAssignment] that [layout] does not set although they are mandatory: they have neither
     * `OPTIONAL` nor `DEFAULT`.
     */
    fun missingFields(classAssignment: PsiElement, layout: Layout): List<PsiElement> {
        val set = layout.entries.mapNotNull { it.field }.toSet()
        return AsnClassSupport.fieldsOf(classAssignment)
            .filter { it !in set && AsnClassSupport.optionalityOf(it) == null && AsnClassSupport.nameOf(it) != null }
    }
}
