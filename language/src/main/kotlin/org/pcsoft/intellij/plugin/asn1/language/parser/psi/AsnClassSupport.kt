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
import com.intellij.psi.PsiFile
import com.intellij.psi.TokenType
import com.intellij.psi.tree.TokenSet
import com.intellij.psi.util.PsiTreeUtil

/**
 * Null-safe PSI queries around information object class assignments (X.681 clauses 9 and 10, e.g.
 * `OPERATION ::= CLASS { &code INTEGER UNIQUE } WITH SYNTAX { CODE &code }`), their fields and their `WITH SYNTAX`
 * list. Works on incomplete trees: every query answers `null`, `false` or an empty list instead of failing when the
 * expected structure is not there.
 */
object AsnClassSupport {
    /**
     * The kind of a field of a class: a value field (`&name`, a lowercase first letter) or a type field (`&Name`, an
     * uppercase first letter), X.681 clause 9.4.
     */
    enum class FieldKind {
        /** A field holding a value of a given type, e.g. `&code INTEGER`. */
        VALUE,

        /** A field holding a type, e.g. `&Argument`. */
        TYPE,
    }

    private val NAME_TOKENS = TokenSet.create(AsnTypes.UPPER_REFERENCE, AsnTypes.IDENTIFIER)

    private val IGNORED = setOf(TokenType.WHITE_SPACE, AsnTypes.LINE_COMMENT, AsnTypes.BLOCK_COMMENT)

    /**
     * The `classFieldList` of [classAssignment], or `null` if it has none (incomplete input).
     */
    fun fieldListOf(classAssignment: PsiElement): PsiElement? =
        classAssignment.node?.findChildByType(AsnTypes.CLASS_FIELD_LIST)?.psi

    /**
     * Every `classField` declared in [classAssignment], in order.
     */
    fun fieldsOf(classAssignment: PsiElement): List<PsiElement> =
        fieldListOf(classAssignment)?.children?.filter { it.node?.elementType == AsnTypes.CLASS_FIELD }.orEmpty()

    /**
     * The `syntaxList` of the `WITH SYNTAX` clause of [classAssignment], or `null` if there is none.
     */
    fun syntaxListOf(classAssignment: PsiElement): PsiElement? =
        classAssignment.node?.findChildByType(AsnTypes.WITH_SYNTAX_CLAUSE)?.findChildByType(AsnTypes.SYNTAX_LIST)?.psi

    /**
     * The name token of [field] (the word behind its ampersand), or `null` if it is missing (incomplete input).
     */
    fun nameElementOf(field: PsiElement): PsiElement? = field.node?.getChildren(NAME_TOKENS)?.firstOrNull()?.psi

    /**
     * The declared name of [field] without the ampersand, or `null` if it is missing (incomplete input).
     */
    fun nameOf(field: PsiElement): String? = nameElementOf(field)?.text

    /**
     * Whether [field] is written with the ampersand its name requires.
     */
    fun hasAmpersand(field: PsiElement): Boolean = field.node?.findChildByType(AsnTypes.AMPERSAND) != null

    /**
     * The kind of [field], told by the first letter of its name, or `null` if its name is missing.
     */
    fun kindOf(field: PsiElement): FieldKind? = when (nameElementOf(field)?.node?.elementType) {
        AsnTypes.UPPER_REFERENCE -> FieldKind.TYPE
        AsnTypes.IDENTIFIER -> FieldKind.VALUE
        else -> null
    }

    /**
     * The `typeNotation` written behind the name of [field], or `null` if there is none.
     */
    fun typeNotationOf(field: PsiElement): PsiElement? = field.node?.findChildByType(AsnTypes.TYPE_NOTATION)?.psi

    /**
     * The `UNIQUE` keyword of [field], or `null` if there is none.
     */
    fun uniqueOf(field: PsiElement): PsiElement? = field.node?.findChildByType(AsnTypes.UNIQUE_KEYWORD)?.psi

    /**
     * The `classFieldOptionality` (`OPTIONAL` or `DEFAULT ...`) of [field], or `null` if there is none.
     */
    fun optionalityOf(field: PsiElement): PsiElement? = field.node?.findChildByType(AsnTypes.CLASS_FIELD_OPTIONALITY)?.psi

    /**
     * The `classField` of [classAssignment] named [name] (without ampersand), or `null` if there is none. With
     * duplicate names the first one wins, the others are reported by the annotator.
     */
    fun fieldByName(classAssignment: PsiElement, name: String): PsiElement? =
        fieldsOf(classAssignment).firstOrNull { nameOf(it) == name }

    /**
     * The `classAssignment` that contains [element], or `null` if it is not inside one.
     */
    fun ownerClassOf(element: PsiElement): PsiElement? =
        generateSequence(element) { it.parent }.firstOrNull { it.node?.elementType == AsnTypes.CLASS_ASSIGNMENT }

    /**
     * The name token of a `syntaxFieldRef` [ref] (the word behind its ampersand), or `null` if it is missing.
     */
    fun nameElementOfRef(ref: PsiElement): PsiElement? = ref.node?.getChildren(NAME_TOKENS)?.firstOrNull()?.psi

    /**
     * The name a `syntaxFieldRef` [ref] refers to, without the ampersand, or `null` if it is missing.
     */
    fun nameOfRef(ref: PsiElement): String? = nameElementOfRef(ref)?.text

    /**
     * Whether the `syntaxFieldRef` [ref] is written with the ampersand its name requires.
     */
    fun hasAmpersandRef(ref: PsiElement): Boolean = ref.node?.findChildByType(AsnTypes.AMPERSAND) != null

    /**
     * The `classField` a `syntaxFieldRef` [ref] refers to: the field of its own class of that name.
     */
    fun resolveRef(ref: PsiElement): PsiElement? {
        val name = nameOfRef(ref) ?: return null
        return fieldByName(ownerClassOf(ref) ?: return null, name)
    }

    /**
     * Whether [element] is written inside the `WITH SYNTAX` list of a class.
     */
    fun isInSyntax(element: PsiElement): Boolean =
        generateSequence(element) { it.parent }.any { it.node?.elementType == AsnTypes.SYNTAX_LIST }

    /**
     * The `classField` that belongs to [element], an element written inside the `WITH SYNTAX` list: the field a
     * reference refers to; for a group the first field it refers to; for a literal word the field of the next
     * reference or group behind it, or else of the nearest one in front of it. If nothing is found inside a group, the
     * enclosing group is asked. `null` if [element] is not written in a `WITH SYNTAX` list or the field is unknown.
     */
    fun fieldOf(element: PsiElement): PsiElement? {
        var item: PsiElement = element
        while (!isSyntaxContainer(item.parent)) {
            if (item is PsiFile || item.node?.elementType == AsnTypes.CLASS_ASSIGNMENT) return null
            item = item.parent ?: return null
        }
        var current: PsiElement? = item
        while (current != null) {
            val found = fieldOfItem(current) ?: if (isReferenceOrGroup(current)) null else fieldOfNeighbour(current)
            if (found != null) return found
            current = current.parent?.takeIf { it.node?.elementType == AsnTypes.SYNTAX_GROUP }
        }
        return null
    }

    private fun isSyntaxContainer(element: PsiElement?): Boolean =
        element?.node?.elementType.let { it == AsnTypes.SYNTAX_LIST || it == AsnTypes.SYNTAX_GROUP }

    private fun isReferenceOrGroup(item: PsiElement): Boolean =
        item.node?.elementType.let { it == AsnTypes.SYNTAX_FIELD_REF || it == AsnTypes.SYNTAX_GROUP }

    private fun fieldOfItem(item: PsiElement): PsiElement? = when (item.node?.elementType) {
        AsnTypes.SYNTAX_FIELD_REF -> resolveRef(item)
        AsnTypes.SYNTAX_GROUP ->
            PsiTreeUtil.findChildrenOfType(item, AsnSyntaxFieldRef::class.java).firstNotNullOfOrNull { resolveRef(it) }

        else -> null
    }

    private fun fieldOfNeighbour(item: PsiElement): PsiElement? {
        val behind = generateSequence(item.nextSibling) { it.nextSibling }
        val inFront = generateSequence(item.prevSibling) { it.prevSibling }
        return (behind + inFront).filter { isReferenceOrGroup(it) }.firstNotNullOfOrNull { fieldOfItem(it) }
    }

    /**
     * The written form [field] has in the `WITH SYNTAX` list of its class, shown as a hint: the innermost group around
     * its reference (`[NAME &name]`), otherwise the literal words in front of the reference and the reference itself
     * (`CODE &code`), with the white space collapsed. `null` if the class has no `WITH SYNTAX` list or it does not
     * mention [field].
     */
    fun syntaxOf(field: PsiElement): String? {
        val name = nameOf(field) ?: return null
        val list = syntaxListOf(ownerClassOf(field) ?: return null) ?: return null
        val ref = PsiTreeUtil.findChildrenOfType(list, AsnSyntaxFieldRef::class.java)
            .firstOrNull { nameOfRef(it) == name } ?: return null
        val group = PsiTreeUtil.getParentOfType(ref, AsnSyntaxGroup::class.java)
        if (group != null) return group.text.replace(WHITE_SPACES, " ").trim()
        val words = ArrayDeque<String>()
        var sibling = ref.prevSibling
        while (sibling != null) {
            val type = sibling.node?.elementType
            if (type == AsnTypes.SYNTAX_WORD) {
                words.addFirst(sibling.text)
            } else if (type !in IGNORED) {
                break
            }
            sibling = sibling.prevSibling
        }
        return (words + ref.text).joinToString(" ")
    }

    private val WHITE_SPACES = Regex("\\s+")
}
