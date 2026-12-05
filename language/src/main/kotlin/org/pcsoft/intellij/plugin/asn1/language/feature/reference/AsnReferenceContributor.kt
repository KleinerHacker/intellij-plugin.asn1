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
import com.intellij.psi.PsiReferenceContributor
import com.intellij.psi.PsiReferenceProvider
import com.intellij.psi.PsiReferenceRegistrar
import com.intellij.util.ProcessingContext
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnDefinedValue
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnEnumeratedValueRef
import org.pcsoft.intellij.plugin.asn1.language.parser.psi.AsnNamedBitValueRef

/**
 * Contributes [AsnNamedBitValueReference] to every `namedBitValueRef`, [AsnEnumeratedValueReference] to every
 * `enumeratedValueRef` and [AsnDefinedValueReference] to every `definedValue`.
 */
class AsnReferenceContributor : PsiReferenceContributor() {
    override fun registerReferenceProviders(registrar: PsiReferenceRegistrar) {
        registrar.registerReferenceProvider(psiElement(AsnNamedBitValueRef::class.java), NamedBitValueRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnEnumeratedValueRef::class.java), EnumeratedValueRefProvider)
        registrar.registerReferenceProvider(psiElement(AsnDefinedValue::class.java), DefinedValueProvider)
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
}
