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
 * Null-safe PSI queries around information object set assignments (X.681 clause 12, e.g.
 * `Operations OPERATION ::= { read | write }`). The parser reads the body of a set as a flat, tolerant sequence of
 * items (skill `parser`); this is where it is told which of them are the elements, the operators and the extension
 * markers. Works on incomplete trees: every query answers `null`, `false` or an empty list instead of failing when the
 * expected structure is not there.
 */
object AsnObjectSetSupport {
    /**
     * The `objectSetAssignment` that contains [element], or `null` if it is not inside one.
     */
    fun ownerSetOf(element: PsiElement): PsiElement? =
        generateSequence(element) { it.parent }.firstOrNull { it.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT }

    /**
     * The `objectSetBody` of [objectSetAssignment], or `null` if it is missing (incomplete input).
     */
    fun bodyOf(objectSetAssignment: PsiElement): PsiElement? =
        objectSetAssignment.node?.findChildByType(AsnTypes.OBJECT_SET_BODY)?.psi

    /**
     * The `definedClass` of [objectSetAssignment], or `null` if it is missing (incomplete input).
     */
    fun definedClassOf(objectSetAssignment: PsiElement): PsiElement? =
        objectSetAssignment.node?.findChildByType(AsnTypes.DEFINED_CLASS)?.psi

    /**
     * The declared name of [objectSetAssignment] (its leading `UPPER_REFERENCE`), or `null` if it is missing.
     */
    fun nameOf(objectSetAssignment: PsiElement): String? =
        objectSetAssignment.node?.findChildByType(AsnTypes.UPPER_REFERENCE)?.psi?.text

    /**
     * Every `objectSetAssignment` declared directly inside [moduleBody], in order.
     */
    fun objectSetAssignmentsOf(moduleBody: PsiElement): List<PsiElement> =
        moduleBody.children.filter { it.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT }

    /**
     * The `objectSetAssignment` declared inside [moduleBody] whose name equals [name], or `null` if there is none.
     */
    fun objectSetAssignmentByName(moduleBody: PsiElement, name: String): PsiElement? =
        objectSetAssignmentsOf(moduleBody).firstOrNull { nameOf(it) == name }

    /**
     * The `classAssignment` [objectSetAssignment] is a set of, or `null` if it is unknown.
     */
    fun classOf(objectSetAssignment: PsiElement): PsiElement? =
        AsnObjectSupport.classOfDefinedClass(definedClassOf(objectSetAssignment) ?: return null)

    /**
     * The items of [container] (an `objectSetBody` or an `objectSetGroup`) in order, the items of a group written in
     * parentheses included; an inline object definition counts as one item. Commas are leaves of the container, the
     * other items are elements, operators, extension markers, groups and inline bodies.
     */
    fun itemsOf(container: PsiElement): List<PsiElement> {
        val items = ArrayList<PsiElement>()
        var child = container.node?.firstChildNode
        while (child != null) {
            val type = child.elementType
            if (type != AsnTypes.LBRACE && type != AsnTypes.RBRACE && type != AsnTypes.LPAREN && type != AsnTypes.RPAREN &&
                child.psi !is com.intellij.psi.PsiWhiteSpace && child.psi !is com.intellij.psi.PsiComment
            ) {
                items += child.psi
            }
            child = child.treeNext
        }
        return items
    }

    /**
     * Every `objectSetElementRef` of [objectSetAssignment], in order, the ones inside a group written in parentheses
     * included; the names inside an inline object definition are no elements of the set.
     */
    fun elementsOf(objectSetAssignment: PsiElement): List<PsiElement> {
        val body = bodyOf(objectSetAssignment) ?: return emptyList()
        val elements = ArrayList<PsiElement>()
        fun visit(container: PsiElement) {
            for (item in itemsOf(container)) {
                when (item.node?.elementType) {
                    AsnTypes.OBJECT_SET_ELEMENT_REF -> elements += item
                    AsnTypes.OBJECT_SET_GROUP -> visit(item)
                }
            }
        }
        visit(body)
        return elements
    }

    /**
     * The `objectAssignment` or `objectSetAssignment` the element [elementRef] names, looked up in its own module, or
     * `null` if the module declares none (or the element is the set it stands in, which is no valid element but is
     * reported by the annotator, so it resolves like any other).
     */
    fun resolveElement(elementRef: PsiElement): PsiElement? {
        val moduleBody = AsnDefinedValueSupport.ownerModuleBody(elementRef) ?: return null
        val name = elementRef.text
        return AsnObjectSupport.objectAssignmentByName(moduleBody, name) ?: objectSetAssignmentByName(moduleBody, name)
    }

    /**
     * The `classAssignment` of [target], an `objectAssignment` or an `objectSetAssignment`; `null` for anything else or
     * if the class is unknown.
     */
    fun classOfTarget(target: PsiElement): PsiElement? = when (target.node?.elementType) {
        AsnTypes.OBJECT_ASSIGNMENT -> AsnObjectSupport.classOf(target)
        AsnTypes.OBJECT_SET_ASSIGNMENT -> classOf(target)
        else -> null
    }

    /**
     * Whether [objectSetAssignment] refers, directly or through other sets, to the set [target]; every set is visited
     * once, so circular references end.
     */
    fun reaches(objectSetAssignment: PsiElement, target: PsiElement): Boolean {
        val visited = HashSet<PsiElement>()
        fun visit(set: PsiElement): Boolean {
            if (!visited.add(set)) return false
            return elementsOf(set).any {
                val resolved = resolveElement(it)
                resolved == target || (resolved?.node?.elementType == AsnTypes.OBJECT_SET_ASSIGNMENT && visit(resolved))
            }
        }
        return visit(objectSetAssignment)
    }
}
