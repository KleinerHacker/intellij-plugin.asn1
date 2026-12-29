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

package org.pcsoft.intellij.plugin.asn1.language.feature.reference

import com.intellij.patterns.PlatformPatterns.psiElement
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiReference
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.util.ProcessingContext
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnAtComponentRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnBlockComment
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnChoiceValueRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnConstraintComponentRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedClass
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedType
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValue
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDocCommentSupport
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumeratedValueRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitValueRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedValueRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectClassFieldRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectFieldRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectSetElementRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnObjectWord
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnSyntaxFieldRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnTypes
import org.pcsoft.intellij.plugin.asn1.language.types.AsnDocTag

/**
 * Contributes [AsnNamedBitValueReference] to every `namedBitValueRef`, [AsnEnumeratedValueReference] to every
 * `enumeratedValueRef`, [AsnDefinedValueReference] to every `definedValue`, [AsnDefinedTypeReference] to every
 * `definedType`, [AsnNamedValueReference] to every
 * `namedValueRef`, [AsnChoiceValueReference] to every `choiceValueRef`, [AsnConstraintComponentReference] to
 * every `constraintComponentRef`, [AsnClassFieldReference] to every `syntaxFieldRef`, [AsnDefinedClassReference] to
 * every `definedClass`, [AsnObjectFieldReference] to every `objectFieldRef` and [AsnObjectWordReference] to every
 * literal word of an object, [AsnObjectSetElementReference] to every `objectSetElementRef` of an object set or a
 * table constraint, [AsnObjectClassFieldReference] to every `objectClassFieldRef` of an ObjectClassFieldType and
 * [AsnAtComponentReference] to every `atComponentRef` of a table constraint's relational reference. A documentation
 * comment gets an [AsnDocRefReference] per `@ref` name and an [AsnDocFieldReference] per `@field` name.
 */
class AsnReferenceContributor : PsiReferenceContributor() {
    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(psiElement(AsnNamedBitValueRef::class.java), NamedBitValueRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnEnumeratedValueRef::class.java), EnumeratedValueRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnDefinedValue::class.java), DefinedValueProvider)
        registrar.registerReferenceProvider(psiElement(AsnDefinedType::class.java), DefinedTypeProvider)
        registrar.registerReferenceProvider(psiElement(AsnNamedValueRef::class.java), NamedValueRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnChoiceValueRef::class.java), ChoiceValueRefProvider)
        registrar.registerReferenceProvider(
            psiElement(AsnConstraintComponentRef::class.java),
            ConstraintComponentRefProvider,
        )
        registrar.registerReferenceProvider(psiElement(AsnSyntaxFieldRef::class.java), SyntaxFieldRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnDefinedClass::class.java), DefinedClassProvider)
        registrar.registerReferenceProvider(psiElement(AsnObjectFieldRef::class.java), ObjectFieldRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnObjectWord::class.java), ObjectWordProvider)
        registrar.registerReferenceProvider(psiElement(AsnObjectSetElementRef::class.java), ObjectSetElementRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnObjectClassFieldRef::class.java), ObjectClassFieldRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnAtComponentRef::class.java), AtComponentRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnBlockComment::class.java), DocCommentProvider)
    }

    private object DocCommentProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext): Array<PsiReference> {
            val comment = element as? AsnBlockComment ?: return PsiReference.EMPTY_ARRAY
            val named = AsnDocCommentSupport.tagsOf(comment.text).mapNotNull<_, PsiReference> { tag ->
                val name = tag.value ?: return@mapNotNull null
                val range = tag.valueRange ?: return@mapNotNull null
                if (tag.tag == AsnDocTag.REF) {
                    AsnDocRefReference(comment, name, tag, range)
                } else {
                    AsnDocFieldReference(comment, name, tag, range)
                }
            }
            // `@see` is free text unless its first word is a definition.
            val seen = AsnDocCommentSupport.seeNamesOf(comment.text).mapNotNull<_, PsiReference> { tag ->
                val name = tag.value ?: return@mapNotNull null
                val range = tag.valueRange ?: return@mapNotNull null
                AsnDocRefReference(comment, name, tag, range).takeIf { it.resolve() != null }
            }
            return (named + seen).toTypedArray()
        }
    }

    private object ObjectSetElementRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnObjectSetElementReference(element))
    }

    private object ObjectClassFieldRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnObjectClassFieldReference(element))
    }

    private object AtComponentRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnAtComponentReference(element))
    }

    private object DefinedClassProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnDefinedClassReference(element))
    }

    private object ObjectFieldRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnObjectFieldReference(element))
    }

    /** Only a word has a reference, a comma has none. */
    private object ObjectWordProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            if (element.firstChild?.node?.elementType == AsnTypes.UPPER_REFERENCE) {
                arrayOf(AsnObjectWordReference(element))
            } else {
                PsiReference.EMPTY_ARRAY
            }
    }

    private object SyntaxFieldRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnClassFieldReference(element))
    }

    private object ConstraintComponentRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnConstraintComponentReference(element))
    }

    private object NamedBitValueRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnNamedBitValueReference(element))
    }

    private object EnumeratedValueRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnEnumeratedValueReference(element))
    }

    private object DefinedValueProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnDefinedValueReference(element))
    }

    private object DefinedTypeProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnDefinedTypeReference(element))
    }

    private object NamedValueRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnNamedValueReference(element))
    }

    private object ChoiceValueRefProvider : PsiReferenceProvider() {
        override fun getReferencesByElement(element: PsiElement, context: ProcessingContext) =
            arrayOf(AsnChoiceValueReference(element))
    }
}
