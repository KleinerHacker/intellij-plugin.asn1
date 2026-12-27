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
 * Null-safe PSI queries around an `objectClassFieldType` (X.681 clause 14, e.g. `OPERATION.&ArgumentType`) and the
 * table constraint that may restrict it (X.682 clauses 10 to 12, e.g. `({Operations}{@operationCode})`). Works on
 * incomplete trees: every query answers `null` instead of failing when the expected structure is not there.
 */
object AsnObjectClassFieldSupport {
    /**
     * The `classAssignment` an `objectClassFieldType` [fieldType] names, or `null` if it is unknown.
     */
    fun classOf(fieldType: PsiElement): PsiElement? {
        val definedClass = fieldType.node?.findChildByType(AsnTypes.DEFINED_CLASS)?.psi ?: return null
        return AsnObjectSupport.classOfDefinedClass(definedClass)
    }

    /**
     * The `classField` an `objectClassFieldRef` [ref] refers to: the field of that name in the class named in front
     * of the "." of its own `objectClassFieldType`.
     */
    fun resolveFieldRef(ref: PsiElement): PsiElement? {
        val fieldType = ref.parent ?: return null
        val classAssignment = classOf(fieldType) ?: return null
        val name = AsnClassSupport.nameOfRef(ref) ?: return null
        return AsnClassSupport.fieldByName(classAssignment, name)
    }

    /**
     * The `componentType` that declares the `typeNotation` a table constraint around [element] restricts, or `null`
     * if [element] is not written inside the type of a component (e.g. a bare `SEQUENCE OF` element).
     */
    fun enclosingComponentOf(element: PsiElement): PsiElement? =
        generateSequence(element.parent) { it.parent }.firstOrNull { it.node?.elementType == AsnTypes.COMPONENT_TYPE }

    /**
     * The `componentTypeList` the enclosing component of [element] is declared in, or `null` if [element] is not
     * written inside the type of a component of a `SEQUENCE`, `SET` or `CHOICE`.
     */
    fun siblingListOf(element: PsiElement): PsiElement? =
        enclosingComponentOf(element)?.parent?.takeIf { it.node?.elementType == AsnTypes.COMPONENT_TYPE_LIST }

    /**
     * The sibling `componentType` an `atComponentRef` [ref] names, or `null` if there is none or [ref] is not
     * written inside a structured type.
     */
    fun resolveAtComponentRef(ref: PsiElement): PsiElement? {
        val list = siblingListOf(ref) ?: return null
        return AsnComponentTypeSupport.componentTypeByName(list, ref.text)
    }

    /**
     * The `typeNotation` declared behind the value field (X.681 clause 9.4, e.g. `&id INTEGER`) that the
     * `objectClassFieldType` inside [typeNotation] names, used by [AsnTypeResolver] to follow a value field to the
     * type its values actually have. `null` if [typeNotation] names no `objectClassFieldType`, the field it names is
     * a type field (an open type with no type of its own), the class or the field is unknown, or the field has no
     * type notation of its own (incomplete input).
     */
    fun fixedTypeNotationOf(typeNotation: PsiElement): PsiElement? {
        val fieldType = typeNotation.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi ?: return null
        val ref = fieldType.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_REF)?.psi ?: return null
        val field = resolveFieldRef(ref) ?: return null
        if (AsnClassSupport.kindOf(field) != AsnClassSupport.FieldKind.VALUE) return null
        return AsnClassSupport.typeNotationOf(field)
    }

    /**
     * Whether [typeNotation] is written as an open type (X.681 clause 14.2): it names a type field of a known class,
     * e.g. `OPERATION.&Argument`. `false` for an unknown class or field and for incomplete input.
     */
    fun isOpenType(typeNotation: PsiElement): Boolean {
        val fieldType = typeNotation.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_TYPE)?.psi ?: return false
        val ref = fieldType.node?.findChildByType(AsnTypes.OBJECT_CLASS_FIELD_REF)?.psi ?: return false
        val field = resolveFieldRef(ref) ?: return false
        return AsnClassSupport.kindOf(field) == AsnClassSupport.FieldKind.TYPE
    }
}
