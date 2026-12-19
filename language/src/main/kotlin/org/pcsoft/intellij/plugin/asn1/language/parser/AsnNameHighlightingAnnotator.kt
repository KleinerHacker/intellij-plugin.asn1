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
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.project.DumbAware
import com.intellij.psi.PsiElement
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnAtComponentReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnChoiceValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnClassFieldReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnConstraintComponentReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedClassReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedTypeReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnDefinedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnEnumeratedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedBitValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnObjectClassFieldReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnObjectFieldReference
import org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnObjectSetElementReference
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnClassSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes

/**
 * Colors the names whose role depends on what they declare or refer to: component names of structured types and the
 * value fields of an information object class like fields, the type fields of a class like generic types, enumeration
 * items and named bits like constants, and every reference like the declaration it resolves to.
 * The names of value, type and class assignments themselves are colored by the [AsnAnnotator], which also reports
 * unresolved references: a reference that resolves to nothing is left alone here.
 */
class AsnNameHighlightingAnnotator : Annotator, DumbAware {
    override fun annotate(element: PsiElement, holder: AnnotationHolder) {
        val key = when (element.node?.elementType) {
            AsnTypes.IDENTIFIER -> keyOfDeclaration(element.parent)
            AsnTypes.UPPER_REFERENCE -> keyOfDeclaration(element.parent)?.takeIf {
                element.parent?.node?.elementType == AsnTypes.CLASS_FIELD
            }
            // The ampersand of a field declaration is colored like the name behind it.
            AsnTypes.AMPERSAND -> when (element.parent?.node?.elementType) {
                AsnTypes.CLASS_FIELD -> keyOfDeclaration(element.parent)
                // The ampersand of a setting of an object is colored like the field it sets.
                AsnTypes.OBJECT_FIELD_SETTING -> element.parent?.node?.findChildByType(AsnTypes.OBJECT_FIELD_REF)?.psi
                    ?.let { keyOfDeclaration(AsnObjectFieldReference(it).resolve()) }
                else -> null
            }
            AsnTypes.OBJECT_FIELD_REF -> keyOfDeclaration(AsnObjectFieldReference(element).resolve())
            AsnTypes.DEFINED_CLASS ->
                AsnSyntaxHighlighter.CLASS_NAME.takeIf { AsnDefinedClassReference(element).resolve() != null }
            AsnTypes.SYNTAX_FIELD_REF -> keyOfDeclaration(AsnClassFieldReference(element).resolve())
            AsnTypes.NAMED_VALUE_REF -> keyOfDeclaration(AsnNamedValueReference(element).resolve())
            AsnTypes.CONSTRAINT_COMPONENT_REF ->
                keyOfDeclaration(AsnConstraintComponentReference(element).resolve())
            AsnTypes.CHOICE_VALUE_REF -> keyOfDeclaration(AsnChoiceValueReference(element).resolve())
            AsnTypes.NAMED_BIT_VALUE_REF -> keyOfDeclaration(AsnNamedBitValueReference(element).resolve())
            AsnTypes.ENUMERATED_VALUE_REF -> keyOfReference(AsnEnumeratedValueReference(element).resolve())
            AsnTypes.DEFINED_VALUE -> keyOfReference(AsnDefinedValueReference(element).resolve())
            AsnTypes.OBJECT_SET_ELEMENT_REF -> keyOfReference(AsnObjectSetElementReference(element).resolve())
            AsnTypes.OBJECT_CLASS_FIELD_REF -> keyOfDeclaration(AsnObjectClassFieldReference(element).resolve())
            AsnTypes.AT_COMPONENT_REF -> keyOfDeclaration(AsnAtComponentReference(element).resolve())
            AsnTypes.DEFINED_TYPE ->
                AsnSyntaxHighlighter.TYPE_NAME.takeIf { AsnDefinedTypeReference(element).resolve() != null }
            else -> null
        } ?: return
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION)
            .range(element)
            .textAttributes(key)
            .create()
    }

    /**
     * The key of a name declared inside a type notation, or `null` if [declaration] is no such declaration.
     */
    private fun keyOfDeclaration(declaration: PsiElement?): TextAttributesKey? =
        when (declaration?.node?.elementType) {
            AsnTypes.COMPONENT_TYPE, AsnTypes.NAMED_TYPE -> AsnSyntaxHighlighter.FIELD_NAME
            AsnTypes.ENUMERATION_ITEM, AsnTypes.NAMED_BIT -> AsnSyntaxHighlighter.CONSTANT_NAME
            AsnTypes.CLASS_FIELD -> when (AsnClassSupport.kindOf(declaration)) {
                AsnClassSupport.FieldKind.TYPE -> AsnSyntaxHighlighter.TYPE_FIELD_NAME
                AsnClassSupport.FieldKind.VALUE -> AsnSyntaxHighlighter.FIELD_NAME
                null -> null
            }
            else -> null
        }

    /**
     * The key of a reference that may also point to a value assignment of the module, besides the declarations of
     * [keyOfDeclaration].
     */
    private fun keyOfReference(declaration: PsiElement?): TextAttributesKey? =
        when (declaration?.node?.elementType) {
            AsnTypes.VALUE_ASSIGNMENT -> AsnSyntaxHighlighter.VALUE_NAME
            AsnTypes.OBJECT_ASSIGNMENT -> AsnSyntaxHighlighter.OBJECT_NAME
            AsnTypes.OBJECT_SET_ASSIGNMENT -> AsnSyntaxHighlighter.OBJECT_SET_NAME
            else -> keyOfDeclaration(declaration)
        }
}
