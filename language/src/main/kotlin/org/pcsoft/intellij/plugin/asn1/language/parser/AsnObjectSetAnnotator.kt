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

package org.pcsoft.intellij.plugin.asn1.language.parser

import com.intellij.lang.annotation.AnnotationHolder
import com.intellij.lang.annotation.Annotator
import com.intellij.lang.annotation.HighlightSeverity
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiErrorElement
import com.intellij.psi.util.PsiTreeUtil
import org.pcsoft.intellij.plugin.asn1.AsnBundle
import org.pcsoft.intellij.plugin.asn1.language.feature.inspection.AsnRemoveUnusedDeclarationFix
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValueSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypeAssignmentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Checks the information object set assignments (X.681 clause 12, e.g. `Operations OPERATION ::= { read | write }`).
 * The parser accepts the body of a set as a flat sequence of items in any order (skill `parser`); this is where the
 * rules are checked: the class exists, every element names an information object or a set of the same class, a set does
 * not contain itself, every operator (`|`, `UNION`, `^`, `INTERSECTION`, `EXCEPT`) has an element on both sides and
 * `ALL` is followed by `EXCEPT`, the extension marker `...` stands once, at the top level, separated by commas, and a
 * group in parentheses is closed. A set that nothing refers to is shown as unused. Works on incomplete trees: whatever
 * is missing is simply skipped.
 */
class AsnObjectSetAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        if (element.node?.elementType != AsnTypes.OBJECT_SET_ASSIGNMENT) return
        checkUnused(element, holder)
        val classAssignment = AsnObjectSetSupport.classOf(element)
        if (classAssignment == null) {
            val definedClass = AsnObjectSetSupport.definedClassOf(element)
            if (definedClass != null) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object-set.class-unknown", definedClass.text))
                    .range(definedClass)
                    .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                    .create()
            }
        }
        val body = AsnObjectSetSupport.bodyOf(element) ?: return
        checkContainer(body, top = true, holder)
        checkElements(element, classAssignment, holder)
    }

    /**
     * Reports a set that nothing refers to, with a quickfix that removes it. A set is used if its name is written
     * anywhere else in the module (as an element of another set); the check is deliberately generous, a name that merely
     * looks like a use counts as one.
     */
    private fun checkUnused(objectSetAssignment: PsiElement, holder: AnnotationHolder) {
        val name = objectSetAssignment.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.psi ?: return
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(objectSetAssignment) ?: return
        val used = PsiTreeUtil.collectElements(moduleBody) {
            it != name && it.node?.elementType == AsnTypes.UPPER_REFERENCE && it.text == name.text
        }.isNotEmpty()
        if (used) return
        holder.newAnnotation(HighlightSeverity.WEAK_WARNING, AsnBundle.message("annotator.object-set.unused", name.text))
            .range(name)
            .textAttributes(AsnSyntaxHighlighter.UNUSED_DECLARATION)
            .withFix(AsnRemoveUnusedDeclarationFix(objectSetAssignment))
            .create()
    }

    /**
     * Checks every element of the set: it names an information object or a set of the module, of the class of this set,
     * and it does not lead back to this set.
     */
    private fun checkElements(objectSetAssignment: PsiElement, classAssignment: PsiElement?, holder: AnnotationHolder) {
        for (element in AsnObjectSetSupport.elementsOf(objectSetAssignment)) {
            val target = AsnObjectSetSupport.resolveElement(element)
            if (target == null) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object-set.element-unknown", element.text))
                    .range(element)
                    .textAttributes(AsnSyntaxHighlighter.UNRESOLVED_REFERENCE)
                    .create()
                continue
            }
            val isSet = target.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT
            if (target == objectSetAssignment || (isSet && AsnObjectSetSupport.reaches(target, objectSetAssignment))) {
                holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message("annotator.object-set.element-cycle", element.text))
                    .range(element)
                    .create()
                continue
            }
            val elementClass = AsnObjectSetSupport.classOfTarget(target)
            if (classAssignment != null && elementClass != null && elementClass != classAssignment) {
                holder.newAnnotation(
                    HighlightSeverity.ERROR,
                    AsnBundle.message(
                        "annotator.object-set.element-class", element.text,
                        AsnTypeAssignmentSupport.nameOf(elementClass).orEmpty(),
                        AsnTypeAssignmentSupport.nameOf(classAssignment).orEmpty(),
                    ),
                ).range(element).create()
            }
        }
    }

    /** What an item of the body of a set is, for the checks of its order. */
    private enum class Kind { COMMA, ELLIPSIS, BINARY, ALL, OPERAND, JUNK }

    private fun kindOf(item: PsiElement): Kind = when (item.node?.elementType) {
        AsnTypes.COMMA -> Kind.COMMA
        AsnTypes.OBJECT_SET_EXTENSION -> Kind.ELLIPSIS
        AsnTypes.OBJECT_SET_OPERATOR ->
            if (item.firstChild?.node?.elementType == AsnTypes.ALL_KEYWORD) Kind.ALL else Kind.BINARY
        AsnTypes.OBJECT_SET_ELEMENT_REF, AsnTypes.OBJECT_SET_GROUP, AsnTypes.OBJECT_BODY -> Kind.OPERAND
        else -> Kind.JUNK
    }

    /**
     * Checks the items of [container], the body of the set or a group in parentheses: items that belong to no element
     * set, the commas and the extension marker (at the top level only), the order of operands and operators of every
     * element set (the parts the commas and the marker separate), and the groups inside.
     */
    private fun checkContainer(container: PsiElement, top: Boolean, holder: AnnotationHolder) {
        val items = AsnObjectSetSupport.itemsOf(container)
        val seq = ArrayList<PsiElement>()
        for (item in items) {
            when {
                kindOf(item) != Kind.JUNK -> seq += item
                item !is PsiErrorElement -> error(holder, item, "annotator.object-set.item-unexpected")
            }
        }
        if (seq.isEmpty()) {
            error(holder, container, "annotator.object-set.empty")
            return
        }
        checkExtension(seq, top, holder)
        val section = ArrayList<PsiElement>()
        for (item in seq) {
            val kind = kindOf(item)
            if (kind == Kind.COMMA || kind == Kind.ELLIPSIS) {
                checkSection(section, holder)
                section.clear()
            } else {
                section += item
            }
            if (kind == Kind.OPERAND && item.node?.elementType == AsnTypes.OBJECT_SET_GROUP) {
                checkContainer(item, top = false, holder)
                if (item.node?.findChildByType(AsnTypes.RPAREN) == null) {
                    error(holder, item.firstChild ?: item, "annotator.object-set.group-unclosed")
                }
            }
        }
        checkSection(section, holder)
    }

    /**
     * Checks the commas and the extension marker (X.681 clause 12.3, `Root , ... , Additional`): the marker stands once
     * and at the top level, the commas next to it separate it from the element sets, any other comma is superfluous.
     */
    private fun checkExtension(seq: List<PsiElement>, top: Boolean, holder: AnnotationHolder) {
        var seen = false
        seq.forEachIndexed { index, item ->
            val previous = seq.getOrNull(index - 1)?.let(::kindOf)
            val next = seq.getOrNull(index + 1)?.let(::kindOf)
            when (kindOf(item)) {
                Kind.COMMA -> when {
                    !top -> error(holder, item, "annotator.object-set.extension-misplaced")
                    previous == null || next == null || (previous == Kind.ELLIPSIS) == (next == Kind.ELLIPSIS) ->
                        error(holder, item, "annotator.object-set.comma-unexpected")
                }

                Kind.ELLIPSIS -> {
                    when {
                        !top -> error(holder, item, "annotator.object-set.extension-misplaced")
                        seen -> error(holder, item, "annotator.object-set.extension-twice")
                        (previous != null && previous != Kind.COMMA) || (next != null && next != Kind.COMMA) ->
                            error(holder, item, "annotator.object-set.extension-separator")
                    }
                    seen = true
                }

                else -> Unit
            }
        }
    }

    /**
     * Checks one element set (X.681 clause 12.3): operands and operators alternate, a binary operator has an operand on
     * both sides, `ALL` stands first and is followed by `EXCEPT`.
     */
    private fun checkSection(section: List<PsiElement>, holder: AnnotationHolder) {
        var expectOperand = true
        var allPending = false
        var reported: PsiElement? = null
        section.forEachIndexed { index, item ->
            when (kindOf(item)) {
                Kind.OPERAND -> {
                    if (!expectOperand) error(holder, item, "annotator.object-set.operator-missing")
                    expectOperand = false
                }

                Kind.BINARY -> {
                    if (allPending) {
                        allPending = false
                    } else if (expectOperand) {
                        error(holder, item, "annotator.object-set.operand-missing", item.text)
                        reported = item
                    }
                    expectOperand = true
                }

                Kind.ALL -> {
                    val next = section.getOrNull(index + 1)
                    if (index != 0 || next?.firstChild?.node?.elementType != AsnTypes.EXCEPT_KEYWORD) {
                        error(holder, item, "annotator.object-set.all-except")
                    } else {
                        allPending = true
                    }
                    expectOperand = true
                }

                else -> Unit
            }
        }
        val last = section.lastOrNull() ?: return
        if (expectOperand && kindOf(last) == Kind.BINARY && last != reported) {
            error(holder, last, "annotator.object-set.operand-missing", last.text)
        }
    }

    private fun error(holder: AnnotationHolder, range: PsiElement, key: String, vararg args: Any) {
        holder.newAnnotation(HighlightSeverity.ERROR, AsnBundle.message(key, *args)).range(range).create()
    }
}
