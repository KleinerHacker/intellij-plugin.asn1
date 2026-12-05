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

import com.intellij.extapi.psi.ASTWrapperPsiElement
import com.intellij.lang.ASTNode
import com.intellij.psi.ContributedReferenceHost
import com.intellij.psi.PsiReference
import com.intellij.psi.impl.source.resolve.reference.ReferenceProvidersRegistry

/**
 * Base class of the generated `namedValueRef` PSI element: a usage site reference to a `componentType` declared
 * in the componentTypeList of the value's own (SEQUENCE/SET) type notation (X.680 clauses 25.8/26.6, e.g. the
 * "name" in `{ name "Max", age 42 }`). The resolve target lookup itself is implemented by
 * [org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnNamedValueReference], contributed via
 * [org.pcsoft.intellij.plugin.asn1.language.feature.reference.AsnReferenceContributor]. Implements
 * [ContributedReferenceHost] so [getReferences] actually delegates to that contributed reference instead of the
 * default empty result every plain [ASTWrapperPsiElement] falls back to.
 */
abstract class AsnNamedValueRefMixin(node: ASTNode) : ASTWrapperPsiElement(node), ContributedReferenceHost {
    override fun getReferences(): Array<PsiReference> = ReferenceProvidersRegistry.getReferencesFromProviders(this)
}
